package com.mssaldos.liquidaciones.domain.usecase.sales

import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.SaleDraftItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SaleMathTest {

    private fun draft(productId: Long, base: Long, sale: Long = base) = SaleDraftItem(
        productId = productId,
        code = "COD-$productId",
        description = "Prenda $productId",
        origin = Origin.MS_STORE,
        basePriceCents = base,
        salePriceCents = sale
    )

    @Test
    fun totals_sumsFinalPricesNotBasePrices() {
        val items = listOf(
            draft(1, base = 3_500, sale = 3_000),
            draft(2, base = 1_850, sale = 2_000),
            draft(3, base = 990)
        )
        val totals = SaleMath.totals(items)
        assertEquals(3, totals.itemsCount)
        assertEquals(3_000L + 2_000L + 990L, totals.totalCents)
    }

    @Test
    fun totals_ofEmptyCartIsZero() {
        val totals = SaleMath.totals(emptyList())
        assertEquals(0, totals.itemsCount)
        assertEquals(0L, totals.totalCents)
    }

    @Test
    fun change_isReceivedMinusTotalAndNeverNegative() {
        assertEquals(1_250L, SaleMath.changeCents(totalCents = 3_750, cashReceivedCents = 5_000))
        assertEquals(0L, SaleMath.changeCents(totalCents = 3_750, cashReceivedCents = 3_750))
        assertEquals(0L, SaleMath.changeCents(totalCents = 3_750, cashReceivedCents = 3_000))
    }

    @Test
    fun missing_isAmountStillNeededAndNeverNegative() {
        assertEquals(750L, SaleMath.missingCents(totalCents = 3_750, cashReceivedCents = 3_000))
        assertEquals(0L, SaleMath.missingCents(totalCents = 3_750, cashReceivedCents = 3_750))
        assertEquals(0L, SaleMath.missingCents(totalCents = 3_000, cashReceivedCents = 5_000))
    }

    @Test
    fun isCashEnough_acceptsExactOrMoreAndRejectsLess() {
        assertTrue(SaleMath.isCashEnough(totalCents = 3_750, cashReceivedCents = 3_750))
        assertTrue(SaleMath.isCashEnough(totalCents = 3_750, cashReceivedCents = 5_000))
        assertFalse(SaleMath.isCashEnough(totalCents = 3_750, cashReceivedCents = 3_749))
    }

    @Test
    fun expectedCashInDrawer_addsCashFundToCashSales() {
        assertEquals(15_000L, SaleMath.expectedCashInDrawer(cashFundCents = 10_000, cashSalesCents = 5_000))
        assertEquals(0L, SaleMath.expectedCashInDrawer(cashFundCents = 0, cashSalesCents = 0))
        assertEquals(5_000L, SaleMath.expectedCashInDrawer(cashFundCents = 5_000, cashSalesCents = 0))
    }
}
