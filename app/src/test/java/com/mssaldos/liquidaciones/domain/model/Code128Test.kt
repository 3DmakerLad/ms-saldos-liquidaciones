package com.mssaldos.liquidaciones.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas del codificador Code 128-B usado en las etiquetas PDF. */
class Code128Test {

    @Test
    fun encode_startsWithStartBAndEndsWithStop() {
        val widths = Code128.encode("MSA001")

        // START B = 104 -> patrón "211214"
        assertEquals(listOf(2, 1, 1, 2, 1, 4), widths.take(6))
        // STOP = 106 -> patrón "2331112" (13 módulos, 7 barras/espacios)
        assertEquals(listOf(2, 3, 3, 1, 1, 1, 2), widths.takeLast(7))
        // 6 (start) + 6 * 6 (datos) + 6 (checksum) + 7 (stop)
        assertEquals(6 + 6 * 6 + 6 + 7, widths.size)
    }

    @Test
    fun encode_checksumMatchesCode128Spec() {
        // "AB": valores 33 y 34; checksum = (104 + 33*1 + 34*2) % 103 = 102 -> patrón "411131"
        val widths = Code128.encode("AB")
        val checksumPattern = widths.subList(6 + 2 * 6, 6 + 3 * 6)
        assertEquals(listOf(4, 1, 1, 1, 3, 1), checksumPattern)
    }

    @Test
    fun encode_acceptsLowercaseInGameB() {
        // 'a' = 97 - 32 = 65 en Code 128-B (mismo valor para minúsculas).
        val widths = Code128.encode("a")
        val dataPattern = widths.subList(6, 12)
        assertEquals(listOf(1, 2, 1, 1, 2, 4), dataPattern)
    }

    @Test
    fun sanitize_trimsDropsNonPrintableAndKeepsMinimumCode() {
        assertEquals("MSA-001", Code128.sanitize("  MSA-001  "))
        assertEquals("AB", Code128.sanitize("A\tB"))
        assertEquals("0", Code128.sanitize("   "))
        assertTrue(Code128.sanitize("x".repeat(80)).length <= 40)
    }

    @Test
    fun encode_isStableForSameInput() {
        assertEquals(Code128.encode("REDI-77"), Code128.encode("REDI-77"))
    }
}
