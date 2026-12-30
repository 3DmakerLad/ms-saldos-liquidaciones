package com.mssaldos.liquidaciones.domain.repository

import com.mssaldos.liquidaciones.domain.model.CashCount
import com.mssaldos.liquidaciones.domain.model.User
import kotlinx.coroutines.flow.Flow

/** Arqueos de caja: conteo físico del efectivo comparado con el esperado del día. */
interface CashCountRepository {

    fun observeCounts(): Flow<List<CashCount>>

    suspend fun getAllCounts(): List<CashCount>

    /**
     * Registra un arqueo: calcula en ese momento el efectivo esperado (fondo de caja + ventas
     * en efectivo de hoy) y guarda la diferencia contra [countedCents].
     */
    suspend fun registerCount(
        actor: User,
        countedCents: Long,
        note: String?,
        now: Long
    ): Result<CashCount>
}
