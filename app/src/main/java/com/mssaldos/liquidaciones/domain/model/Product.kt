package com.mssaldos.liquidaciones.domain.model

/** Prenda en inventario. `code` es el código de barras único de la etiqueta. */
data class Product(
    val id: Long,
    val code: String,
    val description: String,
    val basePriceCents: Long,
    val origin: Origin,
    val status: ProductStatus,
    val entryAt: Long,
    val soldAt: Long? = null,
    val saleId: Long? = null
)
