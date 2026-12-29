package com.mssaldos.liquidaciones.domain.model

/** Estado de una prenda. Cada código de barras corresponde a una unidad. */
enum class ProductStatus(val label: String) {
    AVAILABLE("Disponible"),
    SOLD("Vendida")
}
