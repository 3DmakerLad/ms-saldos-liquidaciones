package com.mssaldos.liquidaciones.domain.model

/** Venta registrada. Solo efectivo en el MVP; el vuelto se calcula con el efectivo recibido. */
data class Sale(
    val id: Long,
    val createdAt: Long,
    val sellerUserId: Long,
    val sellerName: String,
    val totalCents: Long,
    val itemsCount: Int,
    val cashReceivedCents: Long,
    val changeCents: Long
)
