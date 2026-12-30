package com.mssaldos.liquidaciones.domain.model

/** Motivo del cambio de precio registrado en el historial. */
enum class PriceChangeSource(val label: String) {
    EDIT("Edición de la prenda"),
    SALE("Ajuste al vender"),
    COST("Cambio de costo")
}

/** Cambio de precio (base o costo) de una prenda, para consultar su historial. */
data class PriceChange(
    val id: Long,
    val productId: Long,
    val code: String,
    val description: String,
    val oldPriceCents: Long,
    val newPriceCents: Long,
    val source: PriceChangeSource,
    val changedByUserId: Long?,
    val changedByName: String,
    val changedAt: Long
)
