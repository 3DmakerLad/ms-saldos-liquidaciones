package com.mssaldos.liquidaciones.data.excel

import com.mssaldos.liquidaciones.domain.model.ParsedImport
import com.mssaldos.liquidaciones.domain.model.RawImportRow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Pruebas del lector de Excel/CSV para la importación de inventario.
 * El .xlsx de prueba se arma en memoria como un ZIP con los XML mínimos de Office Open XML.
 */
class ImportParserTest {

    private val parser = InventoryImportParser()

    // ------------------------------------------------------------ CSV

    @Test
    fun parseCsv_withStandardHeadersAndRows() {
        val csv = """
            codigo,descripcion,precio_base,origen
            MSA001,Casaca jean azul M,35.50,MS Store
            REDI-77,Polo negro L,20,Redi Store
        """.trimIndent()

        val parsed = parser.parse("ropa.csv", csv.toByteArray(Charsets.UTF_8))

        assertNull(parsed.fatalError)
        assertEquals(
            listOf(
                RawImportRow(2, "MSA001", "Casaca jean azul M", "35.50", "MS Store"),
                RawImportRow(3, "REDI-77", "Polo negro L", "20", "Redi Store")
            ),
            parsed.rows
        )
    }

    @Test
    fun parseCsv_withTildesUppercaseAndAliasesInHeaders() {
        val csv = "Código;Barras;Descripción;Precio Base;Origen\n" +
            "A-1;;Casaca;35,50;MS Store\n"

        val parsed = parser.parse("ropa.csv", csv.toByteArray(Charsets.UTF_8))

        assertNull(parsed.fatalError)
        assertEquals(1, parsed.rows.size)
        // La primera columna que coincide con un alias de código es "Codigo" (columna 0).
        assertEquals("A-1", parsed.rows.single().code)
        assertEquals("Casaca", parsed.rows.single().description)
        assertEquals("35,50", parsed.rows.single().priceRaw)
        assertEquals("MS Store", parsed.rows.single().originRaw)
    }

    @Test
    fun parseCsv_withoutOriginColumn_leavesOriginEmpty() {
        val csv = "CODIGO,DESCRIPCION,PRECIO\nX1,Pantalón,25\n"
        val parsed = parser.parse("lista.csv", csv.toByteArray(Charsets.UTF_8))

        assertNull(parsed.fatalError)
        assertEquals("", parsed.rows.single().originRaw)
    }

    @Test
    fun parseCsv_withBomAndWindows1252Accents() {
        val text = "\uFEFFcodigo,descripcion,precio_base\r\nA1,Casaca de cuero,40\r\n"
        val utf8 = parser.parse("bom.csv", text.toByteArray(Charsets.UTF_8))
        assertNull(utf8.fatalError)
        assertEquals("Casaca de cuero", utf8.rows.single().description)
        assertEquals(2, utf8.rows.single().rowNumber)

        val bytes = "codigo,descripcion,precio_base\r\nA1,Casaca de cuero,40\r\n".toByteArray(Charsets.UTF_8)
        // Reemplaza "cuero" por "cuero" con eñe codificada en Windows-1252 (0xF1) para forzar el fallback.
        val win1252 = "codigo,descripcion,precio_base\r\nA1,Chaqueta de ni".toByteArray(Charsets.US_ASCII) +
            byteArrayOf(0xF1.toByte()) + "a,40\r\n".toByteArray(Charsets.US_ASCII)
        val latin = parser.parse("excel.csv", win1252)
        assertNull(latin.fatalError)
        assertEquals("Chaqueta de niña", latin.rows.single().description)
        assertNotNull(bytes)
    }

    @Test
    fun parseCsv_skipsBlankRowsAndKeepsOriginalRowNumbers() {
        val csv = "codigo,descripcion,precio_base\n\nA1,Casaca,35\n\nA2,Polo,20\n"
        val parsed = parser.parse("lista.csv", csv.toByteArray(Charsets.UTF_8))
        assertNull(parsed.fatalError)
        assertEquals(listOf(3, 5), parsed.rows.map { it.rowNumber })
    }

    @Test
    fun parseCsv_fatalWhenColumnsAreMissing() {
        val parsed = parser.parse("lista.csv", "codigo,descripcion\nA1,Casaca\n".toByteArray())
        assertNotNull(parsed.fatalError)
        assertTrue(parsed.fatalError!!.contains("precio_base"))
        assertTrue(parsed.rows.isEmpty())
    }

    @Test
    fun parseCsv_fatalWhenNoDataRows() {
        val parsed = parser.parse("lista.csv", "codigo,descripcion,precio_base\n".toByteArray())
        assertNotNull(parsed.fatalError)
        assertTrue(parsed.fatalError!!.contains("filas de prendas"))
    }

    @Test
    fun parse_emptyFileIsFatal() {
        val parsed = parser.parse("vacio.csv", ByteArray(0))
        assertNotNull(parsed.fatalError)
        assertTrue(parsed.fatalError!!.contains("vacío"))
    }

    @Test
    fun parse_oldXlsIsRejectedWithHelpfulMessage() {
        val parsed = parser.parse("antiguo.xls", "cualquier cosa".toByteArray())
        assertNotNull(parsed.fatalError)
        assertTrue(parsed.fatalError!!.contains(".xlsx"))
    }

    @Test
    fun parse_corruptZipNamedXlsxIsFatal() {
        val parsed = parser.parse("roto.xlsx", byteArrayOf(0x50, 0x4B, 0x03, 0x04, 0x00, 0x00))
        assertNotNull(parsed.fatalError)
        assertTrue(parsed.fatalError!!.contains("Excel"))
    }

    // ------------------------------------------------------------ XLSX

    @Test
    fun parseXlsx_readsSharedStringsInlineStringsNumbersAndSparseCells() {
        val sharedStrings = listOf(
            "codigo", "descripcion", "precio_base", "origen",
            "MS Store", "Redi Store",
            "MSA001", "Casaca jean azul M", "REDI-77", "Polo negro L"
        )
        val sheet = """
            <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              <sheetData>
                <row r="1">
                  <c r="A1" t="s"><v>0</v></c>
                  <c r="B1" t="s"><v>1</v></c>
                  <c r="C1" t="s"><v>2</v></c>
                  <c r="D1" t="s"><v>3</v></c>
                </row>
                <row r="2">
                  <c r="A2" t="s"><v>6</v></c>
                  <c r="B2" t="s"><v>7</v></c>
                  <c r="C2"><v>35.5</v></c>
                  <c r="D2" t="s"><v>4</v></c>
                </row>
                <row r="3">
                  <c r="A3" t="inlineStr"><is><t>REDI-77</t></is></c>
                  <c r="B3" t="inlineStr"><is><t>Polo negro L</t></is></c>
                  <c r="C3"><v>20</v></c>
                  <c r="D3" t="s"><v>5</v></c>
                </row>
                <row r="4">
                  <c r="A4" t="inlineStr"><is><t>FALTA-PRECIO</t></is></c>
                  <c r="B4" t="inlineStr"><is><t>Falda sin precio</t></is></c>
                </row>
              </sheetData>
            </worksheet>
        """.trimIndent()

        val bytes = xlsx(
            sheetXml = sheet,
            sharedStrings = sharedStrings,
            workbookXml = """<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships"><sheets><sheet name="Inventario" sheetId="1" r:id="rId1"/></sheets></workbook>""",
            relsXml = """<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships"><Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet1.xml"/></Relationships>"""
        )

        val parsed = parser.parse("inventario.xlsx", bytes)

        assertNull(parsed.fatalError)
        assertEquals(
            listOf(
                RawImportRow(2, "MSA001", "Casaca jean azul M", "35.5", "MS Store"),
                RawImportRow(3, "REDI-77", "Polo negro L", "20", "Redi Store"),
                RawImportRow(4, "FALTA-PRECIO", "Falda sin precio", "", "")
            ),
            parsed.rows
        )
    }

    @Test
    fun parseXlsx_withoutWorkbookRels_fallsBackToFirstWorksheet() {
        val sheet = """
            <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              <sheetData>
                <row r="1">
                  <c r="A1" t="inlineStr"><is><t>codigo</t></is></c>
                  <c r="B1" t="inlineStr"><is><t>descripcion</t></is></c>
                  <c r="C1" t="inlineStr"><is><t>precio_base</t></is></c>
                </row>
                <row r="2">
                  <c r="A2" t="inlineStr"><is><t>Z9</t></is></c>
                  <c r="B2" t="inlineStr"><is><t>Gorro</t></is></c>
                  <c r="C2"><v>15</v></c>
                </row>
              </sheetData>
            </worksheet>
        """.trimIndent()
        val bytes = xlsx(sheetXml = sheet, sharedStrings = null, workbookXml = null, relsXml = null)

        val parsed = parser.parse("simple.xlsx", bytes)

        assertNull(parsed.fatalError)
        assertEquals(RawImportRow(2, "Z9", "Gorro", "15", ""), parsed.rows.single())
    }

    @Test
    fun parseXlsx_withSharedStringHavingRichTextRuns_joinsAllText() {
        val sharedStringsXml = """
            <sst xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" count="5" uniqueCount="5">
              <si><t>codigo</t></si>
              <si><t>descripcion</t></si>
              <si><t>precio_base</t></si>
              <si><r><t>Casaca </t></r><r><t>impermeable</t></r></si>
              <si><t>K1</t></si>
            </sst>
        """.trimIndent()
        val sheet = """
            <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
              <sheetData>
                <row r="1">
                  <c r="A1" t="s"><v>0</v></c><c r="B1" t="s"><v>1</v></c><c r="C1" t="s"><v>2</v></c>
                </row>
                <row r="2">
                  <c r="A2" t="s"><v>4</v></c><c r="B2" t="s"><v>3</v></c><c r="C2"><v>48.9</v></c>
                </row>
              </sheetData>
            </worksheet>
        """.trimIndent()
        val bytes = xlsxRaw(
            sheetXml = sheet,
            sharedStringsXml = sharedStringsXml,
            workbookXml = null,
            relsXml = null
        )

        val parsed = parser.parse("rico.xlsx", bytes)

        assertNull(parsed.fatalError)
        assertEquals("Casaca impermeable", parsed.rows.single().description)
        assertEquals("48.9", parsed.rows.single().priceRaw)
    }

    @Test
    fun parseXlsx_emptySheetIsFatal() {
        val bytes = xlsxRaw(
            sheetXml = """<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main"><sheetData/></worksheet>""",
            sharedStringsXml = null,
            workbookXml = null,
            relsXml = null
        )
        val parsed = parser.parse("vacio.xlsx", bytes)
        assertNotNull(parsed.fatalError)
        assertTrue(parsed.fatalError!!.contains("vacía"))
    }

    @Test
    fun parseXlsx_zipWithoutWorksheetIsFatal() {
        val bytes = zipOf(mapOf("xl/workbook.xml" to "<workbook/>"))
        val parsed = parser.parse("sinhoja.xlsx", bytes)
        assertNotNull(parsed.fatalError)
        assertTrue(parsed.fatalError!!.contains("ninguna hoja"))
    }

    @Test
    fun normalizeHeader_removesAccentsAndSigns() {
        assertEquals("precio_base_usd", InventoryImportParser.normalizeHeader("  Precio Base (USD) "))
        assertEquals("codigo_de_barras", InventoryImportParser.normalizeHeader("Código de Barras"))
        assertEquals("descripcion", InventoryImportParser.normalizeHeader("DESCRIPCIÓN"))
        assertEquals("precio_base_usd", InventoryImportParser.normalizeHeader("precio_base_usd"))
    }

    // ------------------------------------------------------------ Helpers

    private fun xlsx(
        sheetXml: String,
        sharedStrings: List<String>?,
        workbookXml: String?,
        relsXml: String?
    ): ByteArray {
        val sharedXml = sharedStrings?.let { values ->
            "<sst xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" count=\"${values.size}\" uniqueCount=\"${values.size}\">" +
                values.joinToString("") { "<si><t>${escapeXml(it)}</t></si>" } +
                "</sst>"
        }
        return xlsxRaw(sheetXml, sharedXml, workbookXml, relsXml)
    }

    private fun xlsxRaw(
        sheetXml: String,
        sharedStringsXml: String?,
        workbookXml: String?,
        relsXml: String?
    ): ByteArray {
        val entries = linkedMapOf<String, String>()
        entries["xl/worksheets/sheet1.xml"] = sheetXml
        sharedStringsXml?.let { entries["xl/sharedStrings.xml"] = it }
        workbookXml?.let { entries["xl/workbook.xml"] = it }
        relsXml?.let { entries["xl/_rels/workbook.xml.rels"] = it }
        // Entradas que el lector debe ignorar.
        entries["docProps/app.xml"] = "<Properties/>"
        entries["xl/styles.xml"] = "<styleSheet/>"
        return zipOf(entries)
    }

    private fun zipOf(entries: Map<String, String>): ByteArray {
        val output = ByteArrayOutputStream()
        ZipOutputStream(output).use { zip ->
            entries.forEach { (name, content) ->
                zip.putNextEntry(ZipEntry(name))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        return output.toByteArray()
    }

    private fun escapeXml(value: String): String = value
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
}
