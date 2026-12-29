package com.mssaldos.liquidaciones.domain.model

/**
 * Resultado de verificar un código de barras en el inventario:
 *  - [NotFound]: el código no está registrado.
 *  - [Available]: existe y está disponible para vender.
 *  - [Sold]: existe pero ya fue vendido (incluye a qué precio y quién lo vendió, si se conoce).
 */
sealed interface VerifyResult {
    val code: String

    data class NotFound(override val code: String) : VerifyResult

    data class Available(
        override val code: String,
        val product: Product
    ) : VerifyResult

    data class Sold(
        override val code: String,
        val product: Product,
        val salePriceCents: Long?,
        val sellerName: String?
    ) : VerifyResult
}
