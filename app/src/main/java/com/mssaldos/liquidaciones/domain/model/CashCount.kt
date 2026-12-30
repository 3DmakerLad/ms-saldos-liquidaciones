package com.mssaldos.liquidaciones.domain.model

/**
 * Arqueo de caja: conteo físico del efectivo al cierre (o en cualquier momento del día)
 * comparado con el efectivo esperado (fondo de caja + ventas en efectivo de hoy).
 *
 * [differenceCents] = [countedCents] - [expectedCents]:
 *  - positivo → sobrante,
 *  - negativo → faltante,
 *  - cero → cuadra exacto.
 */
data class CashCount(
    val id: Long,
    val createdAt: Long,
    val countedByUserId: Long,
    val countedByName: String,
    val expectedCents: Long,
    val countedCents: Long,
    val differenceCents: Long,
    val note: String? = null
) {
    val isSurplus: Boolean get() = differenceCents > 0
    val isShortage: Boolean get() = differenceCents < 0
    val isExact: Boolean get() = differenceCents == 0L
}
