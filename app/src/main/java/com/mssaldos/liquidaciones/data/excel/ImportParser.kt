package com.mssaldos.liquidaciones.data.excel

import com.mssaldos.liquidaciones.domain.model.ParsedImport
import com.mssaldos.liquidaciones.domain.model.RawImportRow
import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.Charset
import java.nio.charset.CodingErrorAction
import java.text.Normalizer
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/** Error de formato que impide importar el archivo (se muestra tal cual al usuario). */
class ImportFormatException(message: String) : Exception(message)

/**
 * Lector de archivos de entrada de ropa.
 *
 * Acepta dos formatos, sin dependencias pesadas (funciona offline):
 *  - **Excel .xlsx** (se lee directamente el XML interno del libro: [XlsxTableReader]).
 *  - **CSV / texto** (separado por coma, punto y coma o tabulador: [CsvTableReader]).
 *
 * La primera fila debe traer los encabezados:
 *   `codigo`, `descripcion`, `precio_base` y (opcional) `origen`.
 * Si `origen` no viene en el archivo (o la celda está vacía), la pantalla de importación usa
 * el origen por defecto elegido. También se aceptan encabezados con tildes o mayúsculas.
 *
 * Este parser solo lee filas crudas; la validación (precio, código repetido, duplicados contra
 * el inventario) la hace [com.mssaldos.liquidaciones.domain.usecase.inventory.BuildImportPreviewUseCase].
 */
@Singleton
class InventoryImportParser @Inject constructor() {

    fun parse(fileName: String, bytes: ByteArray): ParsedImport {
        if (bytes.isEmpty()) {
            return ParsedImport(fatalError = "El archivo está vacío.")
        }
        return try {
            val extension = fileName.substringAfterLast('.', "").lowercase(Locale.ROOT)
            val looksLikeZip = bytes.size >= 2 &&
                bytes[0] == 0x50.toByte() && bytes[1] == 0x4B.toByte()

            val table: List<List<String>> = when {
                extension == "xlsx" || (extension != "csv" && extension != "txt" && looksLikeZip) ->
                    XlsxTableReader.readFirstSheet(bytes)

                extension == "xls" ->
                    throw ImportFormatException(
                        "El formato .xls antiguo no se puede leer. Abre el Excel y guárdalo como .xlsx o .csv."
                    )

                else -> CsvTableReader.read(decodeText(bytes))
            }
            parseTable(table)
        } catch (e: ImportFormatException) {
            ParsedImport(fatalError = e.message ?: "No se pudo leer el archivo.")
        } catch (e: Exception) {
            ParsedImport(
                fatalError = "No se pudo leer el archivo. Verifica que sea un Excel (.xlsx) o un CSV válido y que no esté dañado."
            )
        }
    }

    private fun parseTable(table: List<List<String>>): ParsedImport {
        // Se conserva el número de fila original (como en Excel) para señalar errores con precisión.
        val nonEmpty = table.mapIndexedNotNull { index, cells ->
            if (cells.any { it.isNotBlank() }) (index + 1) to cells else null
        }
        if (nonEmpty.isEmpty()) {
            return ParsedImport(fatalError = "El archivo no tiene datos.")
        }

        val headerCells = nonEmpty.first().second.map { normalizeHeader(it) }
        fun columnIndex(aliases: Set<String>): Int = headerCells.indexOfFirst { it in aliases }

        val codeIndex = columnIndex(CODE_HEADERS)
        val descriptionIndex = columnIndex(DESCRIPTION_HEADERS)
        val priceIndex = columnIndex(PRICE_HEADERS)
        val originIndex = columnIndex(ORIGIN_HEADERS)

        val missing = buildList {
            if (codeIndex < 0) add("codigo")
            if (descriptionIndex < 0) add("descripcion")
            if (priceIndex < 0) add("precio_base")
        }
        if (missing.isNotEmpty()) {
            return ParsedImport(
                fatalError = "Faltan columnas obligatorias en la primera fila: ${missing.joinToString(", ")}. " +
                    "Encabezados esperados: codigo, descripcion, precio_base y origen (opcional)."
            )
        }

        val rows = nonEmpty.drop(1).map { (rowNumber, cells) ->
            RawImportRow(
                rowNumber = rowNumber,
                code = cells.getOrElse(codeIndex) { "" }.trim(),
                description = cells.getOrElse(descriptionIndex) { "" }.trim(),
                priceRaw = cells.getOrElse(priceIndex) { "" }.trim(),
                originRaw = if (originIndex >= 0) cells.getOrElse(originIndex) { "" }.trim() else ""
            )
        }
        if (rows.isEmpty()) {
            return ParsedImport(
                fatalError = "El archivo no tiene filas de prendas debajo de los encabezados."
            )
        }
        return ParsedImport(rows = rows)
    }

    companion object {
        private val CODE_HEADERS = setOf(
            "codigo", "codigo_barras", "codigo_de_barras", "cod", "code", "barcode", "bar_code",
            "sku", "etiqueta", "nro_codigo", "numero_codigo"
        )
        private val DESCRIPTION_HEADERS = setOf(
            "descripcion", "description", "producto", "detalle", "prenda", "nombre", "articulo", "item"
        )
        private val PRICE_HEADERS = setOf(
            "precio_base", "precio", "precio_unitario", "precio_venta", "precio_base_usd",
            "valor", "price", "base_price", "pvp"
        )
        private val ORIGIN_HEADERS = setOf(
            "origen", "origin", "local", "tienda", "proveedor", "sucursal", "procedencia"
        )

        /** Minúsculas, sin tildes, y cualquier signo o espacio convertido en "_". */
        fun normalizeHeader(raw: String): String {
            val withoutAccents = Normalizer.normalize(raw, Normalizer.Form.NFD)
                .replace(ACCENT_REGEX, "")
            return withoutAccents
                .lowercase(Locale.ROOT)
                .replace(NON_ALPHANUMERIC_REGEX, "_")
                .trim('_')
        }

        private val ACCENT_REGEX = Regex("\\p{M}+")
        private val NON_ALPHANUMERIC_REGEX = Regex("[^a-z0-9]+")
    }
}

/**
 * Decodifica texto de un CSV. Intenta UTF-8 estricto (lo usual en Excel y editores modernos)
 * y, si falla, usa Windows-1252 (archivos guardados por Excel en español).
 */
internal fun decodeText(bytes: ByteArray): String {
    val utf8 = Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT)
        .onUnmappableCharacter(CodingErrorAction.REPORT)
    return try {
        utf8.decode(ByteBuffer.wrap(bytes)).toString().removePrefix("\uFEFF")
    } catch (e: CharacterCodingException) {
        val fallback = runCatching { Charset.forName("windows-1252") }.getOrDefault(Charsets.ISO_8859_1)
        String(bytes, fallback).removePrefix("\uFEFF")
    }
}
