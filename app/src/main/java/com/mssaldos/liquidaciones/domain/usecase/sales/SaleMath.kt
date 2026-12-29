package com.mssaldos.liquidaciones.domain.usecase.sales

import com.mssaldos.liquidaciones.domain.model.SaleDraftItem

/** Totales de la venta en curso. */
data class SaleTotals(
    val itemsCount: Int,
    val totalCents: Long
)

/**
 * Cálculos puros de ventas y caja (sin dependencias de Android: se prueban con JUnit).
 * Todos los importes están en centavos de dólar.
 */
object SaleMath {

    /** Suma el precio final de cada prenda del carrito. */
    fun totals(items: List<SaleDraftItem>): SaleTotals =
        SaleTotals(
            itemsCount = items.size,
            totalCents = items.sumOf { it.salePriceCents }
        )

    /** Vuelto a entregar al cliente: efectivo recibido - total (nunca negativo). */
    fun changeCents(totalCents: Long, cashReceivedCents: Long): Long =
        (cashReceivedCents - totalCents).coerceAtLeast(0L)

    /** Cuánto falta por cubrir si el efectivo recibido no alcanza el total. */
    fun missingCents(totalCents: Long, cashReceivedCents: Long): Long =
        (totalCents - cashReceivedCents).coerceAtLeast(0L)

    /** El efectivo recibido alcanza para pagar la venta. */
    fun isCashEnough(totalCents: Long, cashReceivedCents: Long): Boolean =
        cashReceivedCents >= totalCents

    /**
     * Efectivo que debería haber en caja: el fondo de caja (suelto base que siempre se deja)
     * más las ventas en efectivo del período. En el MVP todas las ventas son en efectivo.
     */
    fun expectedCashInDrawer(cashFundCents: Long, cashSalesCents: Long): Long =
        cashFundCents + cashSalesCents
}
