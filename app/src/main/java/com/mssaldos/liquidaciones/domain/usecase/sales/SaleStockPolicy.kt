package com.mssaldos.liquidaciones.domain.usecase.sales

import com.mssaldos.liquidaciones.domain.model.Product
import com.mssaldos.liquidaciones.domain.model.ProductStatus
import com.mssaldos.liquidaciones.domain.model.SaleDraftItem

/**
 * Reglas puras para descontar stock al confirmar una venta (sin Android/Room, fáciles de testear).
 *
 * Se trabaja con una lista de prendas en el mismo orden que [SaleDraftItem]s del carrito.
 */
object SaleStockPolicy {

    /**
     * Revisa que cada prenda del carrito siga existiendo y Disponible.
     * Devuelve el mensaje de conflicto listo para el usuario, o null si todo está bien.
     */
    fun validateAvailability(productsInCartOrder: List<Product?>, items: List<SaleDraftItem>): String? {
        items.forEachIndexed { index, item ->
            val product = productsInCartOrder.getOrNull(index)
            if (product == null) {
                return "La prenda con código ${item.code} ya no existe en el inventario. Quítala de la venta."
            }
            if (product.status != ProductStatus.AVAILABLE) {
                return "La prenda ${product.code} (${product.description}) ya fue vendida. Quítala de la venta."
            }
        }
        return null
    }

    /**
     * Descuenta el stock: devuelve las prendas marcadas como Vendidas, asociadas a [saleId]
     * y con la fecha [now]. No modifica las prendas originales (son inmutables).
     */
    fun applySale(
        productsInCartOrder: List<Product>,
        items: List<SaleDraftItem>,
        saleId: Long,
        now: Long
    ): List<Product> {
        require(productsInCartOrder.size == items.size) {
            "La cantidad de prendas no coincide con el carrito."
        }
        return productsInCartOrder.mapIndexed { index, product ->
            val item = items[index]
            require(product.id == item.productId) {
                "La prenda en la posición $index no coincide con el carrito."
            }
            product.copy(
                status = ProductStatus.SOLD,
                soldAt = now,
                saleId = saleId
            )
        }
    }
}
