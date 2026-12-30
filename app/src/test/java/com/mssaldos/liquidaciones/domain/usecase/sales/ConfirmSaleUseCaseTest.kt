package com.mssaldos.liquidaciones.domain.usecase.sales

import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.Sale
import com.mssaldos.liquidaciones.domain.model.SaleDraftItem
import com.mssaldos.liquidaciones.domain.model.User
import com.mssaldos.liquidaciones.domain.model.UserRole
import com.mssaldos.liquidaciones.domain.repository.ConfirmSaleResult
import com.mssaldos.liquidaciones.testing.FakeSaleRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class ConfirmSaleUseCaseTest {

    private val now = 1_700_000_000_000L
    private val clock: Clock = Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC)
    private val seller = User(
        id = 2,
        username = "empleado",
        displayName = "Luis Empleado",
        role = UserRole.EMPLOYEE,
        isActive = true
    )

    private fun draft(
        productId: Long,
        basePriceCents: Long = 2_000,
        salePriceCents: Long = basePriceCents
    ) = SaleDraftItem(
        productId = productId,
        code = "COD-$productId",
        description = "Prenda $productId",
        origin = Origin.MS_STORE,
        basePriceCents = basePriceCents,
        salePriceCents = salePriceCents,
        priceChangedByUserId = if (salePriceCents != basePriceCents) seller.id else null,
        priceChangedByName = if (salePriceCents != basePriceCents) seller.displayName else null
    )

    @Test
    fun emptyCart_isRejectedWithoutTouchingRepository() = runTest {
        val repository = FakeSaleRepository()
        val useCase = ConfirmSaleUseCase(repository, clock)

        val result = useCase(seller, emptyList(), cashReceivedCents = 5_000)

        assertTrue(result is ConfirmSaleResult.Error)
        assertEquals(0, repository.confirmCalls)
    }

    @Test
    fun negativeSalePrice_isRejected() = runTest {
        val repository = FakeSaleRepository()
        val useCase = ConfirmSaleUseCase(repository, clock)

        val result = useCase(seller, listOf(draft(1, salePriceCents = -1)), cashReceivedCents = 5_000)

        assertTrue(result is ConfirmSaleResult.Error)
        assertEquals(0, repository.confirmCalls)
    }

    @Test
    fun duplicatedProductInCart_isRejected() = runTest {
        val repository = FakeSaleRepository()
        val useCase = ConfirmSaleUseCase(repository, clock)

        val result = useCase(seller, listOf(draft(1), draft(1)), cashReceivedCents = 5_000)

        assertTrue(result is ConfirmSaleResult.Error)
        assertTrue((result as ConfirmSaleResult.Error).message.contains("repetida"))
        assertEquals(0, repository.confirmCalls)
    }

    @Test
    fun insufficientCash_isRejectedWithMissingAmount() = runTest {
        val repository = FakeSaleRepository()
        val useCase = ConfirmSaleUseCase(repository, clock)

        val result = useCase(
            seller,
            listOf(draft(1, salePriceCents = 3_000), draft(2, salePriceCents = 2_500)),
            cashReceivedCents = 5_000
        )

        assertTrue(result is ConfirmSaleResult.Error)
        assertEquals("El efectivo recibido no alcanza. Faltan $5.00.", (result as ConfirmSaleResult.Error).message)
        assertEquals(0, repository.confirmCalls)
    }

    @Test
    fun validSale_delegatesToRepositoryWithCashAndItems() = runTest {
        val repository = FakeSaleRepository()
        repository.nextConfirmResult = ConfirmSaleResult.Success(
            Sale(
                id = 10,
                createdAt = now,
                sellerUserId = seller.id,
                sellerName = seller.displayName,
                totalCents = 4_500,
                itemsCount = 2,
                cashReceivedCents = 5_000,
                changeCents = 500
            )
        )
        val useCase = ConfirmSaleUseCase(repository, clock)
        val items = listOf(
            draft(1, basePriceCents = 3_000, salePriceCents = 2_750),
            draft(2, basePriceCents = 1_750)
        )

        val result = useCase(seller, items, cashReceivedCents = 5_000)

        assertTrue(result is ConfirmSaleResult.Success)
        val sale = (result as ConfirmSaleResult.Success).sale
        assertEquals(4_500L, sale.totalCents)
        assertEquals(500L, sale.changeCents)
        assertEquals(1, repository.confirmCalls)
        assertEquals(seller, repository.lastSeller)
        assertEquals(items, repository.lastItems)
        assertEquals(5_000L, repository.lastCashReceivedCents)
    }

    @Test
    fun exactCash_isAccepted() = runTest {
        val repository = FakeSaleRepository()
        repository.nextConfirmResult = ConfirmSaleResult.Success(
            Sale(
                id = 11,
                createdAt = now,
                sellerUserId = seller.id,
                sellerName = seller.displayName,
                totalCents = 2_000,
                itemsCount = 1,
                cashReceivedCents = 2_000,
                changeCents = 0
            )
        )
        val useCase = ConfirmSaleUseCase(repository, clock)

        val result = useCase(seller, listOf(draft(1)), cashReceivedCents = 2_000)

        assertTrue(result is ConfirmSaleResult.Success)
        assertEquals(1, repository.confirmCalls)
    }

    @Test
    fun transferSale_doesNotRequireCash_andPassesZeroCash() = runTest {
        val repository = FakeSaleRepository()
        repository.nextConfirmResult = ConfirmSaleResult.Success(
            Sale(
                id = 12,
                createdAt = now,
                sellerUserId = seller.id,
                sellerName = seller.displayName,
                totalCents = 2_000,
                itemsCount = 1,
                cashReceivedCents = 0,
                changeCents = 0,
                paymentMethod = com.mssaldos.liquidaciones.domain.model.PaymentMethod.TRANSFER
            )
        )
        val useCase = ConfirmSaleUseCase(repository, clock)

        val result = useCase(
            seller,
            listOf(draft(1)),
            cashReceivedCents = 0,
            paymentMethod = com.mssaldos.liquidaciones.domain.model.PaymentMethod.TRANSFER
        )

        assertTrue(result is ConfirmSaleResult.Success)
        assertEquals(1, repository.confirmCalls)
        assertEquals(com.mssaldos.liquidaciones.domain.model.PaymentMethod.TRANSFER, repository.lastPaymentMethod)
        assertEquals(0L, repository.lastCashReceivedCents)
    }

    @Test
    fun cashSale_usesCashPaymentMethodByDefault() = runTest {
        val repository = FakeSaleRepository()
        repository.nextConfirmResult = ConfirmSaleResult.Success(
            Sale(
                id = 13,
                createdAt = now,
                sellerUserId = seller.id,
                sellerName = seller.displayName,
                totalCents = 2_000,
                itemsCount = 1,
                cashReceivedCents = 2_000,
                changeCents = 0
            )
        )
        val useCase = ConfirmSaleUseCase(repository, clock)

        val result = useCase(seller, listOf(draft(1)), cashReceivedCents = 2_000)

        assertTrue(result is ConfirmSaleResult.Success)
        assertEquals(com.mssaldos.liquidaciones.domain.model.PaymentMethod.CASH, repository.lastPaymentMethod)
        assertEquals(2_000L, repository.lastCashReceivedCents)
    }

    @Test
    fun repositoryErrorMessage_isPropagated() = runTest {
        val repository = FakeSaleRepository()
        repository.nextConfirmResult = ConfirmSaleResult.Error("La prenda COD-1 ya fue vendida.")
        val useCase = ConfirmSaleUseCase(repository, clock)

        val result = useCase(seller, listOf(draft(1)), cashReceivedCents = 2_000)

        assertEquals("La prenda COD-1 ya fue vendida.", (result as ConfirmSaleResult.Error).message)
        assertEquals(1, repository.confirmCalls)
    }
}
