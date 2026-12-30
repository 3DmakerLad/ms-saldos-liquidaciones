package com.mssaldos.liquidaciones.domain.model

/**
 * Prenda dentro de la venta en curso (carrito).
 * `salePriceCents` es el precio final que se cobrará; si difiere de `basePriceCents`,
 * se guarda quién hizo el ajuste (Administrador o Empleado, ambos pueden ajustar).
 */
data class SaleDraftItem(
    val productId: Long,
    val code: String,
    val description: String,
    val origin: Origin,
    val basePriceCents: Long,
    val salePriceCents: Long,
    /** Costo de compra de la prenda (0 = no registrado). Se guarda tal cual al confirmar la venta. */
    val costCents: Long = 0L,
    val priceChangedByUserId: Long? = null,
    val priceChangedByName: String? = null
) {
    val priceChanged: Boolean get() = salePriceCents != basePriceCents

    fun withSalePrice(newPriceCents: Long, actor: User): SaleDraftItem {
        val changed = newPriceCents != basePriceCents
        return copy(
            salePriceCents = newPriceCents,
            priceChangedByUserId = if (changed) actor.id else null,
            priceChangedByName = if (changed) actor.displayName else null
        )
    }
}
