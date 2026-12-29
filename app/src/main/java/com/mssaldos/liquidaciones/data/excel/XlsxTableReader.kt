package com.mssaldos.liquidaciones.data.excel

import org.w3c.dom.Document
import org.w3c.dom.Element
import org.xml.sax.InputSource
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Lector ligero de la primera hoja de un libro Excel `.xlsx` (Office Open XML).
 *
 * Un `.xlsx` es un ZIP con XML: se leen `xl/sharedStrings.xml` (textos compartidos) y la primera
 * hoja de `xl/worksheets/`. No usa Apache POI para mantener el APK pequeño y evitar problemas
 * de compatibilidad en Android; funciona 100 % offline.
 */
object XlsxTableReader {

    private const val MAX_ENTRY_BYTES = 40 * 1024 * 1024
    private const val RELATIONSHIPS_NS = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"

    fun readFirstSheet(bytes: ByteArray): List<List<String>> {
        val entries = readZipEntries(bytes)
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()

        val sheetPath = resolveFirstSheetPath(entries)
            ?: entries.keys
                .filter { it.startsWith("xl/worksheets/") && it.endsWith(".xml") }
                .sorted()
                .firstOrNull()
            ?: throw ImportFormatException("El archivo de Excel no contiene ninguna hoja de cálculo.")

        val sheetBytes = entries[sheetPath]
            ?: throw ImportFormatException("No se pudo leer la hoja de cálculo del Excel.")

        val rows = parseSheet(sheetBytes, sharedStrings)
        if (rows.isEmpty()) {
            throw ImportFormatException("La hoja de cálculo está vacía.")
        }
        return rows
    }

    // ---------------------------------------------------------------- ZIP

    private fun readZipEntries(bytes: ByteArray): Map<String, ByteArray> {
        val wanted: (String) -> Boolean = { name ->
            name == "xl/sharedStrings.xml" ||
                name == "xl/workbook.xml" ||
                name == "xl/_rels/workbook.xml.rels" ||
                (name.startsWith("xl/worksheets/") && name.endsWith(".xml"))
        }
        val result = HashMap<String, ByteArray>()
        try {
            ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
                while (true) {
                    val entry = zip.nextEntry ?: break
                    if (entry.isDirectory) continue
                    val name = entry.name.replace('\\', '/').trimStart('/')
                    if (!wanted(name)) continue
                    val out = ByteArrayOutputStream()
                    val buffer = ByteArray(16 * 1024)
                    var total = 0
                    while (true) {
                        val read = zip.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (total > MAX_ENTRY_BYTES) {
                            throw ImportFormatException("El archivo de Excel es demasiado grande para importarlo.")
                        }
                        out.write(buffer, 0, read)
                    }
                    result[name] = out.toByteArray()
                    zip.closeEntry()
                }
            }
        } catch (e: ImportFormatException) {
            throw e
        } catch (e: Exception) {
            throw ImportFormatException("El archivo no es un Excel (.xlsx) válido o está dañado.")
        }
        if (result.isEmpty()) {
            throw ImportFormatException("El archivo no es un Excel (.xlsx) válido o está dañado.")
        }
        return result
    }

    // ---------------------------------------------------------------- Libro / relaciones

    private fun resolveFirstSheetPath(entries: Map<String, ByteArray>): String? {
        val workbook = entries["xl/workbook.xml"] ?: return null
        val rels = entries["xl/_rels/workbook.xml.rels"] ?: return null
        val relId = runCatching {
            val doc = parseXml(workbook)
            val sheets = doc.getElementsByTagName("sheet")
            val first = sheets.item(0) as? Element ?: return@runCatching null
            val byNamespace = first.getAttributeNS(RELATIONSHIPS_NS, "id").orEmpty()
            val id = byNamespace.ifBlank { first.getAttribute("r:id") }
            id.ifBlank { null }
        }.getOrNull() ?: return null

        return runCatching {
            val doc = parseXml(rels)
            val relationships = doc.getElementsByTagName("Relationship")
            var target: String? = null
            for (i in 0 until relationships.length) {
                val rel = relationships.item(i) as? Element ?: continue
                if (rel.getAttribute("Id") == relId) {
                    target = rel.getAttribute("Target")
                    break
                }
            }
            target?.let { normalizeTarget(it) }
        }.getOrNull()
    }

    private fun normalizeTarget(target: String): String {
        val cleaned = target.replace('\\', '/').trim()
        return when {
            cleaned.startsWith("/") -> cleaned.trimStart('/')
            cleaned.startsWith("xl/") -> cleaned
            else -> "xl/$cleaned"
        }
    }

    // ---------------------------------------------------------------- Hoja

    private fun parseSheet(bytes: ByteArray, sharedStrings: List<String>): List<List<String>> {
        val doc = parseXml(bytes)
        val rowNodes = doc.getElementsByTagName("row")
        val rowMaps = HashMap<Int, MutableMap<Int, String>>()
        var maxRow = 0
        var lastRowNumber = 0

        for (i in 0 until rowNodes.length) {
            val rowEl = rowNodes.item(i) as? Element ?: continue
            val rowNumber = rowEl.getAttribute("r").toIntOrNull() ?: (lastRowNumber + 1)
            lastRowNumber = rowNumber
            val cells = rowMaps.getOrPut(rowNumber) { HashMap() }

            var lastColumnIndex = -1
            val cellNodes = rowEl.getElementsByTagName("c")
            for (j in 0 until cellNodes.length) {
                val cellEl = cellNodes.item(j) as? Element ?: continue
                val ref = cellEl.getAttribute("r")
                val columnIndex = if (ref.isNotBlank()) columnIndexFromRef(ref) else lastColumnIndex + 1
                lastColumnIndex = columnIndex
                cells[columnIndex] = readCellValue(cellEl, sharedStrings)
            }
            if (rowNumber > maxRow) maxRow = rowNumber
        }

        // Tabla densa: fila 1..maxRow, rellenando con celdas vacías las columnas faltantes.
        return (1..maxRow).map { rowNumber ->
            val cells = rowMaps[rowNumber]
            if (cells == null || cells.isEmpty()) {
                emptyList()
            } else {
                val maxColumn = cells.keys.maxOrNull() ?: -1
                (0..maxColumn).map { column -> cells[column] ?: "" }
            }
        }
    }

    private fun readCellValue(cell: Element, sharedStrings: List<String>): String {
        return when (cell.getAttribute("t")) {
            "inlineStr" -> collectText(cell, "t")
            "s" -> {
                val rawIndex = firstChildText(cell, "v")?.trim().orEmpty()
                val index = rawIndex.toIntOrNull()
                if (index != null && index in sharedStrings.indices) sharedStrings[index] else ""
            }
            else -> firstChildText(cell, "v") ?: ""
        }
    }

    private fun firstChildText(parent: Element, tag: String): String? {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val node = children.item(i)
            if (node is Element && node.tagName == tag) return node.textContent
        }
        return null
    }

    private fun collectText(parent: Element, tag: String): String {
        val nodes = parent.getElementsByTagName(tag)
        val builder = StringBuilder()
        for (i in 0 until nodes.length) {
            builder.append(nodes.item(i).textContent ?: "")
        }
        return builder.toString()
    }

    private fun columnIndexFromRef(ref: String): Int {
        var result = 0
        for (ch in ref) {
            if (ch.isLetter()) {
                result = result * 26 + (ch.uppercaseChar() - 'A' + 1)
            } else {
                break
            }
        }
        return (result - 1).coerceAtLeast(0)
    }

    // ---------------------------------------------------------------- Textos compartidos

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val doc = parseXml(bytes)
        val items = doc.getElementsByTagName("si")
        return (0 until items.length).map { index ->
            val item = items.item(index) as? Element ?: return@map ""
            collectText(item, "t")
        }
    }

    // ---------------------------------------------------------------- XML seguro

    private fun parseXml(bytes: ByteArray): Document {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = false
        runCatching { factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
        runCatching { factory.setFeature("http://xml.org/sax/features/external-general-entities", false) }
        runCatching { factory.setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
        runCatching { factory.isXIncludeAware = false }
        runCatching { factory.isExpandEntityReferences = false }
        val builder = factory.newDocumentBuilder()
        return builder.parse(InputSource(ByteArrayInputStream(bytes)))
    }
}
