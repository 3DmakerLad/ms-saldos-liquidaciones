package com.mssaldos.liquidaciones.domain.usecase.settings

import com.mssaldos.liquidaciones.domain.model.AppSettings
import com.mssaldos.liquidaciones.domain.repository.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class UpdateCashFundUseCaseTest {

    private class FakeSettingsRepository(initialCents: Long = 0L) : SettingsRepository {
        private val state = MutableStateFlow(AppSettings(cashFundCents = initialCents))
        override val settings: Flow<AppSettings> = state
        override suspend fun setCashFundCents(cents: Long) {
            state.value = state.value.copy(cashFundCents = cents)
        }
        fun current(): AppSettings = state.value
    }

    @Test
    fun negativeCashFund_isRejected() = runTest {
        val repository = FakeSettingsRepository(initialCents = 5_000)
        val useCase = UpdateCashFundUseCase(repository)

        val result = useCase(-1)

        assertTrue(result.isFailure)
        assertEquals("El fondo de caja no puede ser negativo.", result.exceptionOrNull()?.message)
        assertEquals(5_000L, repository.current().cashFundCents)
    }

    @Test
    fun zeroCashFund_isAllowed() = runTest {
        val repository = FakeSettingsRepository(initialCents = 5_000)
        val useCase = UpdateCashFundUseCase(repository)

        val result = useCase(0)

        assertTrue(result.isSuccess)
        assertEquals(0L, repository.current().cashFundCents)
    }

    @Test
    fun positiveCashFund_isSaved() = runTest {
        val repository = FakeSettingsRepository()
        val useCase = UpdateCashFundUseCase(repository)

        val result = useCase(10_000)

        assertTrue(result.isSuccess)
        assertEquals(10_000L, repository.current().cashFundCents)
    }
}
