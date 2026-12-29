package com.mssaldos.liquidaciones.domain.usecase.settings

import com.mssaldos.liquidaciones.domain.repository.SettingsRepository
import javax.inject.Inject

/** Actualiza el fondo de caja (efectivo base para dar suelto). */
class UpdateCashFundUseCase @Inject constructor(
    private val settingsRepository: SettingsRepository
) {
    suspend operator fun invoke(cashFundCents: Long): Result<Unit> {
        if (cashFundCents < 0) {
            return Result.failure(IllegalArgumentException("El fondo de caja no puede ser negativo."))
        }
        return runCatching { settingsRepository.setCashFundCents(cashFundCents) }
    }
}
