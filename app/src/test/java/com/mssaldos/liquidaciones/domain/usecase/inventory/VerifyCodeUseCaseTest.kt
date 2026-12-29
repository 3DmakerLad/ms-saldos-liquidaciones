package com.mssaldos.liquidaciones.domain.usecase.inventory

import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.Product
import com.mssaldos.liquidaciones.domain.model.ProductStatus
import com.mssaldos.liquidaciones.domain.model.Sale
import com.mssaldos.liquidaciones.domain.model.SaleItem
import com.mssaldos.liquidaciones.domain.model.VerifyResult
import com.mssaldos.liquidaciones.testing.FakeProductRepository
import com.mssaldos.liquidaciones.testing.FakeSaleRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VerifyCodeUseCaseTest {

    private val availableProduct = Product(
        id = 1,
        code = "MSA001",
        description = "Casaca jean azul M",
        basePriceCents = 3_500,
        origin = Origin.MS_STORE,
        status = ProductStatus.AVAILABLE,
        entryAt = 1_000L
    )

    private val soldProduct = Product(
        id = 2,
        code = "REDI-77",
        description = "Polo negro L",
        basePriceCents = 2_000,
        origin = Origin.REDI_STORE,
        status = ProductStatus.SOLD,
        entryAt = 900L,
        soldAt = 5_000L,
        saleId = 7L
    )

    private val sale = Sale(
        id = 7,
        createdAt = 5_000L,
        sellerUserId = 2,
        sellerName = "Luis Empleado",
        totalCents = 1_750,
        itemsCount = 1,
        cashReceivedCents = 2_000,
        changeCents = 250
    )

    private val saleItem = SaleItem(
        id = 20,
        saleId = 7,
        productId = 2,
        code = "REDI-77",
        description = "Polo negro L",
        origin = Origin.REDI_STORE,
        basePriceCents = 2_000,
        salePriceCents = 1_750,
        priceChanged = true,
        priceChangedByUserId = 2,
        priceChangedByName = "Luis Empleado"
    )

    private fun useCase(
        products: List<Product> = listOf(availableProduct, soldProduct),
        sales: List<Sale> = listOf(sale),
        items: List<SaleItem> = listOf(saleItem)
    ) = VerifyCodeUseCase(
        productRepository = FakeProductRepository(products),
        saleRepository = FakeSaleRepository(sales, items)
    )

    @Test
    fun blankCode_isNotFound() = runTest {
        val result = useCase().invoke("   ")
        assertTrue(result is VerifyResult.NotFound)
        assertEquals("", result.code)
    }

    @Test
    fun unknownCode_isNotFoundWithTrimmedCode() = runTest {
        val result = useCase().invoke("  NO-EXISTE  ")
        assertTrue(result is VerifyResult.NotFound)
        assertEquals("NO-EXISTE", result.code)
    }

    @Test
    fun availableCode_returnsAvailableWithProductDataAndPrice() = runTest {
        val result = useCase().invoke("  MSA001 ")
        assertTrue(result is VerifyResult.Available)
        val available = result as VerifyResult.Available
        assertEquals("MSA001", available.code)
        assertEquals(availableProduct, available.product)
        assertEquals(3_500L, available.product.basePriceCents)
        assertEquals(Origin.MS_STORE, available.product.origin)
    }

    @Test
    fun soldCode_returnsSoldWithSalePriceAndSeller() = runTest {
        val result = useCase().invoke("REDI-77")
        assertTrue(result is VerifyResult.Sold)
        val sold = result as VerifyResult.Sold
        assertEquals("REDI-77", sold.code)
        assertEquals(soldProduct, sold.product)
        assertEquals(1_750L, sold.salePriceCents)
        assertEquals("Luis Empleado", sold.sellerName)
        assertEquals(5_000L, sold.product.soldAt)
    }

    @Test
    fun soldCodeWithoutSaleDetails_stillReportsSold() = runTest {
        val result = useCase(sales = emptyList(), items = emptyList()).invoke("REDI-77")
        assertTrue(result is VerifyResult.Sold)
        val sold = result as VerifyResult.Sold
        assertNull(sold.salePriceCents)
        assertNull(sold.sellerName)
        assertEquals(ProductStatus.SOLD, sold.product.status)
    }
}
