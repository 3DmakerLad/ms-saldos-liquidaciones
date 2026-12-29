package com.mssaldos.liquidaciones.domain.usecase.inventory

import com.mssaldos.liquidaciones.domain.model.ProductStatus
import com.mssaldos.liquidaciones.domain.model.VerifyResult
import com.mssaldos.liquidaciones.domain.repository.ProductRepository
import com.mssaldos.liquidaciones.domain.repository.SaleRepository
import javax.inject.Inject

/**
 * Verifica un código de barras:
 *  - "" o inexistente -> [VerifyResult.NotFound] ("No registrado").
 *  - Disponible -> [VerifyResult.Available].
 *  - Vendida -> [VerifyResult.Sold] ("Ya vendido"), con precio de venta y vendedor si existen.
 */
class VerifyCodeUseCase @Inject constructor(
    private val productRepository: ProductRepository,
    private val saleRepository: SaleRepository
) {
    suspend operator fun invoke(rawCode: String): VerifyResult {
        val code = rawCode.trim()
        if (code.isEmpty()) return VerifyResult.NotFound(code)

        val product = productRepository.getByCode(code) ?: return VerifyResult.NotFound(code)
        return when (product.status) {
            ProductStatus.AVAILABLE -> VerifyResult.Available(code, product)
            ProductStatus.SOLD -> {
                val item = saleRepository.getLastItemForProduct(product.id)
                val sale = product.saleId?.let { saleRepository.getSaleById(it) }
                VerifyResult.Sold(
                    code = code,
                    product = product,
                    salePriceCents = item?.salePriceCents,
                    sellerName = sale?.sellerName
                )
            }
        }
    }
}
