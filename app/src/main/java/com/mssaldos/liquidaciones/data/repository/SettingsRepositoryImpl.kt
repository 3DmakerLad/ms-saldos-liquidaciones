package com.mssaldos.liquidaciones.data.repository

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.mssaldos.liquidaciones.domain.model.AppSettings
import com.mssaldos.liquidaciones.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.msDataStore by preferencesDataStore(name = "ms_settings")

/**
 * Configuración local en DataStore (archivo de preferencias de la app).
 * Se guarda el fondo de caja: el efectivo que siempre se deja en caja para dar suelto.
 */
@Singleton
class SettingsRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context
) : SettingsRepository {

    private object Keys {
        val CASH_FUND_CENTS = longPreferencesKey("cash_fund_cents")
    }

    override val settings: Flow<AppSettings> = context.msDataStore.data
        .catch { error ->
            if (error is IOException) emit(emptyPreferences()) else throw error
        }
        .map { prefs ->
            AppSettings(cashFundCents = prefs[Keys.CASH_FUND_CENTS] ?: 0L)
        }

    override suspend fun setCashFundCents(cents: Long) {
        context.msDataStore.edit { prefs ->
            prefs[Keys.CASH_FUND_CENTS] = cents.coerceAtLeast(0L)
        }
    }
}
