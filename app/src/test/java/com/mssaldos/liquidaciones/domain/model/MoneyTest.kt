package com.mssaldos.liquidaciones.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MoneyTest {

    @Test
    fun format_usesUsDollarWithTwoDecimals() {
        assertEquals("\$0.00", Money.format(0))
        assertEquals("\$35.00", Money.format(3_500))
        assertEquals("\$0.05", Money.format(5))
        assertEquals("\$1,234.56", Money.format(123_456))
    }

    @Test
    fun formatPlain_hasNoSymbolOrThousandsSeparator() {
        assertEquals("35.00", Money.formatPlain(3_500))
        assertEquals("0.05", Money.formatPlain(5))
        assertEquals("1234.56", Money.formatPlain(123_456))
    }

    @Test
    fun parseToCents_acceptsCommonFormats() {
        assertEquals(3_500L, Money.parseToCents("35"))
        assertEquals(3_550L, Money.parseToCents("35.5"))
        assertEquals(3_550L, Money.parseToCents("35.50"))
        assertEquals(3_550L, Money.parseToCents("35,50"))
        assertEquals(3_500L, Money.parseToCents("\$ 35.00"))
        assertEquals(3_500L, Money.parseToCents("US\$ 35"))
        assertEquals(3_500L, Money.parseToCents("S/ 35"))
        assertEquals(3_500L, Money.parseToCents("S/. 35"))
        assertEquals(123_450L, Money.parseToCents("1,234.50"))
        assertEquals(123_450L, Money.parseToCents("1.234,50"))
        assertEquals(150_025L, Money.parseToCents("1.500,25"))
        assertEquals(150_000L, Money.parseToCents("1,500"))
        assertEquals(0L, Money.parseToCents("0"))
        assertEquals(99L, Money.parseToCents("0.99"))
        assertEquals(3_500L, Money.parseToCents("  35.00  "))
    }

    @Test
    fun parseToCents_returnsNullForInvalidValues() {
        assertNull(Money.parseToCents(null))
        assertNull(Money.parseToCents(""))
        assertNull(Money.parseToCents("   "))
        assertNull(Money.parseToCents("abc"))
        assertNull(Money.parseToCents("-5"))
        assertNull(Money.parseToCents("+5"))
        assertNull(Money.parseToCents("35 USD extra"))
        assertNull(Money.parseToCents("35.5.5.5"))
    }

    @Test
    fun parseToCents_roundsExtraDecimalsHalfUp() {
        assertEquals(3_600L, Money.parseToCents("35.999"))
        assertEquals(3_556L, Money.parseToCents("35.555"))
    }

    @Test
    fun parseToCents_acceptsGroupedThousandsAndRejectsMalformedGroups() {
        assertEquals(123_456_700L, Money.parseToCents("1.234.567"))
        assertEquals(123_456_789L, Money.parseToCents("1.234.567,89"))
        assertEquals(123_456_789L, Money.parseToCents("1,234,567.89"))
        assertNull(Money.parseToCents("1.23.456"))
        assertNull(Money.parseToCents("1,23,4"))
        assertNull(Money.parseToCents("35.5.5.5"))
    }
}
