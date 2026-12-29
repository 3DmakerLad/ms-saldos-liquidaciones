package com.mssaldos.liquidaciones.domain.model

/** Detalle de una venta. Guarda el precio base y el precio final por si se ajustó al vender. */
data class SaleItem(
    val id: Long,
    val saleId: Long,
    val productId: Long,
    val code: String,
    val description: String,
    val origin: Origin,
    val basePriceCents: Long,
    val salePriceCents: Long,
    val priceChanged: Boolean,
    val priceChangedByUserId: Long?,
    val priceChangedByName: String?
)
