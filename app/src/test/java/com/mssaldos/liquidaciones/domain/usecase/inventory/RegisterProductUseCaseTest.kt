package com.mssaldos.liquidaciones.domain.usecase.inventory

import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.Product
import com.mssaldos.liquidaciones.domain.model.ProductStatus
import com.mssaldos.liquidaciones.testing.FakeProductRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class RegisterProductUseCaseTest {

    private val now = 1_700_000_000_000L
    private val clock: Clock = Clock.fixed(Instant.ofEpochMilli(now), ZoneOffset.UTC)

    @Test
    fun blankCode_isRejected() = runTest {
        val repository = FakeProductRepository()
        val useCase = RegisterProductUseCase(repository, clock)

        val result = useCase("   ", "Casaca", 3_500, Origin.MS_STORE)

        assertTrue(result.isFailure)
        assertEquals("El código es obligatorio.", result.exceptionOrNull()?.message)
        assertTrue(repository.products.isEmpty())
    }

    @Test
    fun blankDescription_isRejected() = runTest {
        val repository = FakeProductRepository()
        val useCase = RegisterProductUseCase(repository, clock)

        val result = useCase("MSA001", "  ", 3_500, Origin.MS_STORE)

        assertTrue(result.isFailure)
        assertEquals("La descripción es obligatoria.", result.exceptionOrNull()?.message)
        assertTrue(repository.products.isEmpty())
    }

    @Test
    fun nonPositivePrice_isRejected() = runTest {
        val repository = FakeProductRepository()
        val useCase = RegisterProductUseCase(repository, clock)

        assertEquals(
            "El precio base debe ser mayor a 0.",
            useCase("MSA001", "Casaca", 0, Origin.MS_STORE).exceptionOrNull()?.message
        )
        assertEquals(
            "El precio base debe ser mayor a 0.",
            useCase("MSA001", "Casaca", -100, Origin.MS_STORE).exceptionOrNull()?.message
        )
        assertTrue(repository.products.isEmpty())
    }

    @Test
    fun validProduct_isRegisteredAvailableWithTrimmedFields() = runTest {
        val repository = FakeProductRepository()
        val useCase = RegisterProductUseCase(repository, clock)

        val result = useCase("  MSA001  ", "  Casaca jean azul M  ", 3_550, Origin.REDI_STORE)

        assertTrue(result.isSuccess)
        val product: Product = result.getOrThrow()
        assertEquals("MSA001", product.code)
        assertEquals("Casaca jean azul M", product.description)
        assertEquals(3_550L, product.basePriceCents)
        assertEquals(Origin.REDI_STORE, product.origin)
        assertEquals(ProductStatus.AVAILABLE, product.status)
        assertEquals(now, product.entryAt)
        assertEquals(listOf(product), repository.products)
    }

    @Test
    fun duplicateCode_returnsFailureFromRepository() = runTest {
        val existing = Product(
            id = 1,
            code = "MSA001",
            description = "Existente",
            basePriceCents = 3_500,
            origin = Origin.MS_STORE,
            status = ProductStatus.AVAILABLE,
            entryAt = 1L
        )
        val repository = FakeProductRepository(listOf(existing))
        val useCase = RegisterProductUseCase(repository, clock)

        val result = useCase("MSA001", "Otra casaca", 4_000, Origin.MS_STORE)

        assertTrue(result.isFailure)
        assertEquals(1, repository.products.size)
        assertEquals("Existente", repository.products.single().description)
    }
}
