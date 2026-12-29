package com.mssaldos.liquidaciones.data.excel

import org.junit.Assert.assertEquals
import org.junit.Test

class CsvTableReaderTest {

    @Test
    fun read_commaSeparatedWithHeaderAndRows() {
        val rows = CsvTableReader.read(
            "codigo,descripcion,precio_base,origen\n" +
                "MSA001,Casaca jean azul M,35.50,MS Store\n" +
                "REDI-77,Polo negro L,20,Redi Store\n"
        )
        assertEquals(
            listOf(
                listOf("codigo", "descripcion", "precio_base", "origen"),
                listOf("MSA001", "Casaca jean azul M", "35.50", "MS Store"),
                listOf("REDI-77", "Polo negro L", "20", "Redi Store")
            ),
            rows
        )
    }

    @Test
    fun read_detectsSemicolonAndTab() {
        val semicolon = CsvTableReader.read("codigo;descripcion;precio_base\nA1;Pantalón;25,50\n")
        assertEquals(listOf("A1", "Pantalón", "25,50"), semicolon[1])

        val tab = CsvTableReader.read("codigo\tdescripcion\tprecio_base\nB2\tFalda\t30\n")
        assertEquals(listOf("B2", "Falda", "30"), tab[1])
    }

    @Test
    fun read_supportsQuotedFieldsWithDelimitersAndNewlines() {
        val rows = CsvTableReader.read(
            "codigo,descripcion,precio_base\n" +
                "\"A,1\",\"Casaca \"\"premium\"\"\ncon forro\",35.50\n" +
                "B2,\"Polo, cuello alto\",20\n"
        )
        assertEquals(3, rows.size)
        assertEquals(listOf("A,1", "Casaca \"premium\"\ncon forro", "35.50"), rows[1])
        assertEquals(listOf("B2", "Polo, cuello alto", "20"), rows[2])
    }

    @Test
    fun read_supportsCrlfAndCrLineEndings() {
        assertEquals(2, CsvTableReader.read("a,b\r\n1,2\r\n").size)
        assertEquals(2, CsvTableReader.read("a,b\r1,2\r").size)
        assertEquals(listOf("1", "2"), CsvTableReader.read("a,b\r\n1,2\r\n")[1])
    }

    @Test
    fun read_keepsEmptyFieldsAndTrailingDelimiter() {
        val rows = CsvTableReader.read("a,b,c\n1,,3\n,,\n")
        assertEquals(listOf("1", "", "3"), rows[1])
        assertEquals(listOf("", "", ""), rows[2])
    }

    @Test
    fun read_emptyTextReturnsNoRows() {
        assertEquals(emptyList<List<String>>(), CsvTableReader.read(""))
    }

    @Test
    fun detectDelimiter_ignoresDelimitersInsideQuotes() {
        assertEquals(';', CsvTableReader.detectDelimiter("\"a,b,c\";d;e"))
        assertEquals(',', CsvTableReader.detectDelimiter("codigo,descripcion"))
        assertEquals(',', CsvTableReader.detectDelimiter("sin delimitadores"))
        // La primera línea en blanco se salta.
        assertEquals(';', CsvTableReader.detectDelimiter("\n\ncodigo;descripcion\n"))
    }

    @Test
    fun decodeText_removesUtf8BomAndKeepsAccents() {
        val bytes = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + "descripción".toByteArray(Charsets.UTF_8)
        assertEquals("descripción", decodeText(bytes))
    }

    @Test
    fun decodeText_fallsBackToWindows1252() {
        // "descripción" codificado en Windows-1252 (0xF3 para ó), inválido en UTF-8.
        val bytes = "descripci".toByteArray(Charsets.US_ASCII) + byteArrayOf(0xF3.toByte()) + "n".toByteArray(Charsets.US_ASCII)
        assertEquals("descripción", decodeText(bytes))
    }
}
