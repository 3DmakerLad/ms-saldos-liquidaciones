package com.mssaldos.liquidaciones.domain.usecase.sales

import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.Product
import com.mssaldos.liquidaciones.domain.model.ProductStatus
import com.mssaldos.liquidaciones.domain.model.SaleDraftItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas de la regla que descuenta el stock al confirmar una venta. */
class SaleStockPolicyTest {

    private fun product(id: Long, status: ProductStatus = ProductStatus.AVAILABLE) = Product(
        id = id,
        code = "COD-$id",
        description = "Prenda $id",
        basePriceCents = 2_000,
        origin = Origin.MS_STORE,
        status = status,
        entryAt = 100L,
        soldAt = if (status == ProductStatus.SOLD) 150L else null,
        saleId = if (status == ProductStatus.SOLD) 99L else null
    )

    private fun draft(id: Long, salePrice: Long = 2_000) = SaleDraftItem(
        productId = id,
        code = "COD-$id",
        description = "Prenda $id",
        origin = Origin.MS_STORE,
        basePriceCents = 2_000,
        salePriceCents = salePrice
    )

    @Test
    fun validateAvailability_acceptsAllAvailableProducts() {
        val products = listOf(product(1), product(2))
        val items = listOf(draft(1), draft(2, salePrice = 1_500))
        assertNull(SaleStockPolicy.validateAvailability(products, items))
    }

    @Test
    fun validateAvailability_reportsMissingProduct() {
        val items = listOf(draft(1), draft(2))
        val error = SaleStockPolicy.validateAvailability(listOf(product(1), null), items)
        assertNotNull(error)
        assertTrue(error!!.contains("COD-2"))
        assertTrue(error.contains("ya no existe"))
    }

    @Test
    fun validateAvailability_reportsAlreadySoldProduct() {
        val items = listOf(draft(1), draft(2))
        val error = SaleStockPolicy.validateAvailability(
            listOf(product(1), product(2, status = ProductStatus.SOLD)),
            items
        )
        assertNotNull(error)
        assertTrue(error!!.contains("COD-2"))
        assertTrue(error.contains("ya fue vendida"))
    }

    @Test
    fun applySale_marksEveryCartProductAsSoldAndDecrementsAvailableStock() {
        val products = listOf(product(1), product(2))
        val items = listOf(draft(1), draft(2, salePrice = 1_500))
        assertEquals(2, products.count { it.status == ProductStatus.AVAILABLE })

        val sold = SaleStockPolicy.applySale(products, items, saleId = 77L, now = 5_000L)

        assertEquals(2, sold.size)
        assertTrue(sold.all { it.status == ProductStatus.SOLD })
        assertTrue(sold.all { it.soldAt == 5_000L })
        assertTrue(sold.all { it.saleId == 77L })
        assertEquals(listOf(1L, 2L), sold.map { it.id })

        val stockAfter = products.map { original ->
            sold.first { it.id == original.id }
        }
        assertEquals(0, stockAfter.count { it.status == ProductStatus.AVAILABLE })
        assertEquals(2, stockAfter.count { it.status == ProductStatus.SOLD })
    }

    @Test
    fun applySale_doesNotMutateOriginalProducts() {
        val original = product(1)
        val sold = SaleStockPolicy.applySale(listOf(original), listOf(draft(1)), saleId = 5L, now = 900L)
        assertEquals(ProductStatus.AVAILABLE, original.status)
        assertNull(original.soldAt)
        assertNull(original.saleId)
        assertEquals(ProductStatus.SOLD, sold.single().status)
    }

    @Test(expected = IllegalArgumentException::class)
    fun applySale_rejectsMismatchedProductOrder() {
        SaleStockPolicy.applySale(listOf(product(2)), listOf(draft(1)), saleId = 1L, now = 1L)
    }

    @Test(expected = IllegalArgumentException::class)
    fun applySale_rejectsDifferentSizes() {
        SaleStockPolicy.applySale(listOf(product(1)), listOf(draft(1), draft(2)), saleId = 1L, now = 1L)
    }
}
