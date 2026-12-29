package com.mssaldos.liquidaciones.domain.usecase.reports

import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.Product
import com.mssaldos.liquidaciones.domain.model.ProductStatus
import com.mssaldos.liquidaciones.domain.model.Sale
import com.mssaldos.liquidaciones.domain.model.SaleItem
import com.mssaldos.liquidaciones.domain.usecase.sales.SaleMath
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters

/** Rango de tiempo [fromInclusive, toExclusive) en milisegundos. */
data class TimeRange(
    val fromInclusive: Long,
    val toExclusive: Long
) {
    operator fun contains(millis: Long): Boolean = millis >= fromInclusive && millis < toExclusive
}

/** Totales de un período (día, semana, mes o histórico). */
data class PeriodTotals(
    val totalCents: Long = 0L,
    val salesCount: Int = 0,
    val itemsCount: Int = 0
)

/** Ventas por origen de la ropa. */
data class OriginTotals(
    val origin: Origin,
    val totalCents: Long = 0L,
    val itemsCount: Int = 0
)

/** Resumen completo para el Dashboard y la pantalla de Reportes. */
data class ReportSummary(
    val stockAvailable: Int,
    val stockSold: Int,
    val stockTotal: Int,
    val availableByOrigin: Map<Origin, Int>,
    val soldByOrigin: Map<Origin, Int>,
    val today: PeriodTotals,
    val week: PeriodTotals,
    val month: PeriodTotals,
    val allTime: PeriodTotals,
    val salesByOrigin: Map<Origin, OriginTotals>,
    val cashFundCents: Long,
    val cashSalesTodayCents: Long,
    val expectedCashTodayCents: Long
)

/**
 * Calcula los reportes a partir de los datos locales. Funciones puras y testeables.
 *
 * Reglas de fechas (con la zona horaria local del celular):
 *  - Hoy: desde las 00:00 de hoy hasta las 00:00 de mañana (exclusivo).
 *  - Semana: desde el lunes 00:00 de la semana actual hasta las 00:00 de mañana.
 *  - Mes: desde el día 1 del mes actual 00:00 hasta las 00:00 de mañana.
 *  - Histórico: todas las ventas.
 */
object ReportCalculator {

    fun dayRange(date: LocalDate, zone: ZoneId): TimeRange {
        val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return TimeRange(start, end)
    }

    fun weekRange(date: LocalDate, zone: ZoneId): TimeRange {
        val monday = date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        val start = monday.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return TimeRange(start, end)
    }

    fun monthRange(date: LocalDate, zone: ZoneId): TimeRange {
        val firstDay = date.withDayOfMonth(1)
        val start = firstDay.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        return TimeRange(start, end)
    }

    private fun totalsFor(sales: List<Sale>, range: TimeRange?): PeriodTotals {
        val filtered = if (range == null) sales else sales.filter { it.createdAt in range }
        return PeriodTotals(
            totalCents = filtered.sumOf { it.totalCents },
            salesCount = filtered.size,
            itemsCount = filtered.sumOf { it.itemsCount }
        )
    }

    fun build(
        products: List<Product>,
        sales: List<Sale>,
        saleItems: List<SaleItem>,
        cashFundCents: Long,
        nowMillis: Long,
        zone: ZoneId
    ): ReportSummary {
        val todayDate = Instant.ofEpochMilli(nowMillis).atZone(zone).toLocalDate()
        val day = dayRange(todayDate, zone)
        val week = weekRange(todayDate, zone)
        val month = monthRange(todayDate, zone)

        val available = products.filter { it.status == ProductStatus.AVAILABLE }
        val sold = products.filter { it.status == ProductStatus.SOLD }

        val todayTotals = totalsFor(sales, day)

        val originTotals = Origin.entries.associateWith { origin ->
            val items = saleItems.filter { it.origin == origin }
            OriginTotals(
                origin = origin,
                totalCents = items.sumOf { it.salePriceCents },
                itemsCount = items.size
            )
        }

        return ReportSummary(
            stockAvailable = available.size,
            stockSold = sold.size,
            stockTotal = products.size,
            availableByOrigin = Origin.entries.associateWith { origin -> available.count { it.origin == origin } },
            soldByOrigin = Origin.entries.associateWith { origin -> sold.count { it.origin == origin } },
            today = todayTotals,
            week = totalsFor(sales, week),
            month = totalsFor(sales, month),
            allTime = totalsFor(sales, null),
            salesByOrigin = originTotals,
            cashFundCents = cashFundCents,
            cashSalesTodayCents = todayTotals.totalCents,
            expectedCashTodayCents = SaleMath.expectedCashInDrawer(cashFundCents, todayTotals.totalCents)
        )
    }
}
