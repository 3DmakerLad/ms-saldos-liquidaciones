package com.mssaldos.liquidaciones.domain.repository

import com.mssaldos.liquidaciones.domain.model.AppSettings
import kotlinx.coroutines.flow.Flow

/** Configuración local del negocio (por ahora: fondo de caja para dar suelto). */
interface SettingsRepository {

    val settings: Flow<AppSettings>

    suspend fun setCashFundCents(cents: Long)
}
