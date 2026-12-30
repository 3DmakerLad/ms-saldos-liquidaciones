package com.mssaldos.liquidaciones.domain.usecase.reports

import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.Product
import com.mssaldos.liquidaciones.domain.model.ProductStatus
import com.mssaldos.liquidaciones.domain.model.Sale
import com.mssaldos.liquidaciones.domain.model.SaleItem
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

/** Pruebas del cálculo de reportes: stock, períodos, orígenes y caja. */
class ReportCalculatorTest {

    private val zone: ZoneId = ZoneOffset.UTC

    // Miércoles 14 de enero de 2026, 15:00 UTC.
    private val now = LocalDateTime.of(2026, 1, 14, 15, 0).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun millis(year: Int, month: Int, day: Int, hour: Int = 12, minute: Int = 0): Long =
        LocalDateTime.of(year, month, day, hour, minute).toInstant(ZoneOffset.UTC).toEpochMilli()

    private fun product(
        id: Long,
        origin: Origin,
        status: ProductStatus = ProductStatus.AVAILABLE
    ) = Product(
        id = id,
        code = "COD-$id",
        description = "Prenda $id",
        basePriceCents = 2_000,
        origin = origin,
        status = status,
        entryAt = 1L,
        soldAt = if (status == ProductStatus.SOLD) 2L else null,
        saleId = if (status == ProductStatus.SOLD) 1L else null
    )

    private fun sale(
        id: Long,
        createdAt: Long,
        totalCents: Long,
        itemsCount: Int,
        paymentMethod: com.mssaldos.liquidaciones.domain.model.PaymentMethod =
            com.mssaldos.liquidaciones.domain.model.PaymentMethod.CASH
    ) = Sale(
        id = id,
        createdAt = createdAt,
        sellerUserId = 2,
        sellerName = "Vendedor",
        totalCents = totalCents,
        itemsCount = itemsCount,
        cashReceivedCents = if (paymentMethod == com.mssaldos.liquidaciones.domain.model.PaymentMethod.CASH) totalCents else 0,
        changeCents = 0,
        paymentMethod = paymentMethod
    )

    private fun saleItem(
        id: Long,
        saleId: Long,
        productId: Long,
        origin: Origin,
        salePriceCents: Long
    ) = SaleItem(
        id = id,
        saleId = saleId,
        productId = productId,
        code = "COD-$productId",
        description = "Prenda $productId",
        origin = origin,
        basePriceCents = 2_000,
        salePriceCents = salePriceCents,
        priceChanged = salePriceCents != 2_000L,
        priceChangedByUserId = if (salePriceCents != 2_000L) 2L else null,
        priceChangedByName = if (salePriceCents != 2_000L) "Vendedor" else null
    )

    private val products = listOf(
        product(1, Origin.MS_STORE, ProductStatus.AVAILABLE),
        product(2, Origin.MS_STORE, ProductStatus.AVAILABLE),
        product(3, Origin.REDI_STORE, ProductStatus.AVAILABLE),
        product(4, Origin.MS_STORE, ProductStatus.SOLD),
        product(5, Origin.REDI_STORE, ProductStatus.SOLD),
        product(6, Origin.REDI_STORE, ProductStatus.SOLD)
    )

    // Ventas: hoy (2), lunes de esta semana (1), diciembre 2025 (1).
    private val sales = listOf(
        sale(id = 10, createdAt = millis(2026, 1, 14, 9, 30), totalCents = 3_000, itemsCount = 1),
        sale(id = 11, createdAt = millis(2026, 1, 14, 14, 59), totalCents = 4_500, itemsCount = 2),
        sale(id = 12, createdAt = millis(2026, 1, 12, 10, 0), totalCents = 2_000, itemsCount = 1),
        sale(id = 13, createdAt = millis(2025, 12, 20, 11, 0), totalCents = 5_000, itemsCount = 2)
    )

    private val saleItems = listOf(
        saleItem(100, 10, 4, Origin.MS_STORE, 3_000),
        saleItem(101, 11, 5, Origin.REDI_STORE, 2_500),
        saleItem(102, 11, 6, Origin.REDI_STORE, 2_000),
        saleItem(103, 12, 7, Origin.MS_STORE, 2_000),
        saleItem(104, 13, 8, Origin.MS_STORE, 3_000),
        saleItem(105, 13, 9, Origin.REDI_STORE, 2_000)
    )

    private fun build(cashFundCents: Long = 10_000L, nowMillis: Long = now) = ReportCalculator.build(
        products = products,
        sales = sales,
        saleItems = saleItems,
        cashFundCents = cashFundCents,
        nowMillis = nowMillis,
        zone = zone
    )

    @Test
    fun stock_countsAvailableSoldAndTotalByOrigin() {
        val report = build()

        assertEquals(3, report.stockAvailable)
        assertEquals(3, report.stockSold)
        assertEquals(6, report.stockTotal)
        assertEquals(2, report.availableByOrigin[Origin.MS_STORE])
        assertEquals(1, report.availableByOrigin[Origin.REDI_STORE])
        assertEquals(1, report.soldByOrigin[Origin.MS_STORE])
        assertEquals(2, report.soldByOrigin[Origin.REDI_STORE])
    }

    @Test
    fun periods_useCalendarDayWeekMonthAndAllTime() {
        val report = build()

        // Hoy: ventas 10 y 11 (todas en efectivo por defecto).
        assertEquals(
            PeriodTotals(totalCents = 7_500, salesCount = 2, itemsCount = 3, cashCents = 7_500, transferCents = 0),
            report.today
        )
        // Semana (lunes 12 a hoy): ventas 10, 11 y 12.
        assertEquals(
            PeriodTotals(totalCents = 9_500, salesCount = 3, itemsCount = 4, cashCents = 9_500, transferCents = 0),
            report.week
        )
        // Mes (1 de enero a hoy): las mismas tres ventas.
        assertEquals(
            PeriodTotals(totalCents = 9_500, salesCount = 3, itemsCount = 4, cashCents = 9_500, transferCents = 0),
            report.month
        )
        // Histórico: las cuatro ventas.
        assertEquals(
            PeriodTotals(totalCents = 14_500, salesCount = 4, itemsCount = 6, cashCents = 14_500, transferCents = 0),
            report.allTime
        )
    }

    @Test
    fun saleJustBeforeMidnight_countsToday_butNextDayDoesNot() {
        val lastMinute = ReportCalculator.build(
            products = emptyList(),
            sales = listOf(sale(id = 1, createdAt = millis(2026, 1, 14, 23, 59), totalCents = 1_000, itemsCount = 1)),
            saleItems = emptyList(),
            cashFundCents = 0,
            nowMillis = now,
            zone = zone
        )
        assertEquals(1_000L, lastMinute.today.totalCents)

        // Una venta de mañana (00:00 del 15) no debe entrar en "hoy".
        val nextDayStart = ReportCalculator.build(
            products = emptyList(),
            sales = listOf(sale(id = 1, createdAt = millis(2026, 1, 15, 0, 0), totalCents = 1_000, itemsCount = 1)),
            saleItems = emptyList(),
            cashFundCents = 0,
            nowMillis = now,
            zone = zone
        )
        assertEquals(0L, nextDayStart.today.totalCents)
        assertEquals(0L, nextDayStart.month.totalCents)
        assertEquals(1_000L, nextDayStart.allTime.totalCents)
    }

    @Test
    fun salesByOrigin_sumFinalSalePricesOfAllTime() {
        val report = build()

        val ms = report.salesByOrigin.getValue(Origin.MS_STORE)
        assertEquals(3_000L + 2_000L + 3_000L, ms.totalCents)
        assertEquals(3, ms.itemsCount)
        assertEquals(Origin.MS_STORE, ms.origin)

        val redi = report.salesByOrigin.getValue(Origin.REDI_STORE)
        assertEquals(2_500L + 2_000L + 2_000L, redi.totalCents)
        assertEquals(3, redi.itemsCount)
    }

    @Test
    fun cashStatus_isCashFundPlusTodaysCashSales() {
        val report = build(cashFundCents = 10_000L)

        assertEquals(10_000L, report.cashFundCents)
        assertEquals(7_500L, report.cashSalesTodayCents)
        assertEquals(17_500L, report.expectedCashTodayCents)
    }

    @Test
    fun cashStatus_withoutFundOrSales_isZero() {
        val report = ReportCalculator.build(
            products = emptyList(),
            sales = emptyList(),
            saleItems = emptyList(),
            cashFundCents = 0,
            nowMillis = now,
            zone = zone
        )

        assertEquals(0, report.stockTotal)
        assertEquals(PeriodTotals(), report.today)
        assertEquals(0L, report.expectedCashTodayCents)
        assertEquals(0L, report.salesByOrigin.getValue(Origin.MS_STORE).totalCents)
    }

    @Test
    fun ranges_startOnMondayAndFirstOfMonth() {
        val wednesday = LocalDateTime.of(2026, 1, 14, 15, 0).toLocalDate()
        val week = ReportCalculator.weekRange(wednesday, zone)
        assertEquals(millis(2026, 1, 12, 0, 0), week.fromInclusive)
        assertEquals(millis(2026, 1, 15, 0, 0), week.toExclusive)

        val month = ReportCalculator.monthRange(wednesday, zone)
        assertEquals(millis(2026, 1, 1, 0, 0), month.fromInclusive)
        assertEquals(millis(2026, 1, 15, 0, 0), month.toExclusive)

        val day = ReportCalculator.dayRange(wednesday, zone)
        assertEquals(millis(2026, 1, 14, 0, 0), day.fromInclusive)
        assertEquals(millis(2026, 1, 14, 23, 59), day.fromInclusive + 23 * 60 * 60 * 1000L + 59 * 60 * 1000L)
    }

    @Test
    fun weekRange_onSunday_startsPreviousMonday() {
        val sunday = LocalDateTime.of(2026, 1, 18, 15, 0).toLocalDate()
        val week = ReportCalculator.weekRange(sunday, zone)
        assertEquals(millis(2026, 1, 12, 0, 0), week.fromInclusive)
        assertEquals(millis(2026, 1, 19, 0, 0), week.toExclusive)
    }

    @Test
    fun transferSales_doNotAddToExpectedCash() {
        val list = listOf(
            sale(id = 1, createdAt = millis(2026, 1, 14, 10, 0), totalCents = 3_000, itemsCount = 1),
            sale(
                id = 2, createdAt = millis(2026, 1, 14, 11, 0), totalCents = 5_000, itemsCount = 2,
                paymentMethod = com.mssaldos.liquidaciones.domain.model.PaymentMethod.TRANSFER
            )
        )
        val report = ReportCalculator.build(
            products = emptyList(),
            sales = list,
            saleItems = emptyList(),
            cashFundCents = 10_000L,
            nowMillis = now,
            zone = zone
        )

        assertEquals(8_000L, report.today.totalCents)
        assertEquals(3_000L, report.today.cashCents)
        assertEquals(5_000L, report.today.transferCents)
        assertEquals(3_000L, report.cashSalesTodayCents)
        assertEquals(5_000L, report.transferSalesTodayCents)
        assertEquals(13_000L, report.expectedCashTodayCents)
    }

    @Test
    fun voidedSales_areExcludedFromTotalsAndReportedSeparately() {
        val voided = sale(id = 3, createdAt = millis(2026, 1, 14, 12, 0), totalCents = 7_000, itemsCount = 2)
            .copy(
                status = com.mssaldos.liquidaciones.domain.model.SaleStatus.VOIDED,
                voidedAt = millis(2026, 1, 14, 12, 30),
                voidedByName = "Administrador",
                voidReason = "Error de cobro"
            )
        val report = ReportCalculator.build(
            products = emptyList(),
            sales = listOf(
                sale(id = 1, createdAt = millis(2026, 1, 14, 10, 0), totalCents = 3_000, itemsCount = 1),
                voided
            ),
            saleItems = emptyList(),
            cashFundCents = 10_000L,
            nowMillis = now,
            zone = zone
        )

        assertEquals(3_000L, report.today.totalCents)
        assertEquals(1, report.today.salesCount)
        assertEquals(3_000L, report.allTime.totalCents)
        assertEquals(13_000L, report.expectedCashTodayCents)
        assertEquals(1, report.voidedSalesCount)
        assertEquals(7_000L, report.voidedTotalCents)
    }

    @Test
    fun profit_usesOnlyItemsWithRegisteredCost() {
        val itemWithCost = SaleItem(
            id = 1, saleId = 10, productId = 4, code = "COD-4", description = "Prenda 4",
            origin = Origin.MS_STORE, basePriceCents = 3_000, salePriceCents = 3_000,
            costCents = 1_200, priceChanged = false,
            priceChangedByUserId = null, priceChangedByName = null
        )
        val itemWithoutCost = SaleItem(
            id = 2, saleId = 11, productId = 5, code = "COD-5", description = "Prenda 5",
            origin = Origin.REDI_STORE, basePriceCents = 2_500, salePriceCents = 2_500,
            costCents = 0, priceChanged = false,
            priceChangedByUserId = null, priceChangedByName = null
        )
        val report = ReportCalculator.build(
            products = emptyList(),
            sales = listOf(
                sale(id = 10, createdAt = millis(2026, 1, 14, 9, 30), totalCents = 3_000, itemsCount = 1),
                sale(id = 11, createdAt = millis(2026, 1, 14, 14, 59), totalCents = 2_500, itemsCount = 1)
            ),
            saleItems = listOf(itemWithCost, itemWithoutCost),
            cashFundCents = 0,
            nowMillis = now,
            zone = zone
        )

        assertEquals(1_800L, report.profitTodayCents)
        assertEquals(1_800L, report.profitAllTimeCents)
        assertEquals(1, report.itemsWithCostCount)
    }
}
