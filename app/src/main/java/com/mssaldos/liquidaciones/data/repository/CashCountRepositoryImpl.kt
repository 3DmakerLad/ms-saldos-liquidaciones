package com.mssaldos.liquidaciones.data.repository

import com.mssaldos.liquidaciones.data.local.dao.CashCountDao
import com.mssaldos.liquidaciones.data.local.dao.SaleDao
import com.mssaldos.liquidaciones.data.local.entity.CashCountEntity
import com.mssaldos.liquidaciones.domain.model.CashCount
import com.mssaldos.liquidaciones.domain.model.PaymentMethod
import com.mssaldos.liquidaciones.domain.model.SaleStatus
import com.mssaldos.liquidaciones.domain.model.User
import com.mssaldos.liquidaciones.domain.repository.CashCountRepository
import com.mssaldos.liquidaciones.domain.repository.SettingsRepository
import com.mssaldos.liquidaciones.domain.usecase.reports.ReportCalculator
import com.mssaldos.liquidaciones.domain.usecase.sales.SaleMath
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.time.Clock
import java.time.Instant
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Arqueos de caja sobre Room.
 * El efectivo esperado se calcula igual que en Reportes: fondo de caja + ventas en efectivo de
 * hoy (solo ventas completadas). Las ventas por transferencia no entran al efectivo.
 */
@Singleton
class CashCountRepositoryImpl @Inject constructor(
    private val cashCountDao: CashCountDao,
    private val saleDao: SaleDao,
    private val settingsRepository: SettingsRepository,
    private val clock: Clock
) : CashCountRepository {

    override fun observeCounts(): Flow<List<CashCount>> =
        cashCountDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getAllCounts(): List<CashCount> =
        cashCountDao.getAll().map { it.toDomain() }

    override suspend fun registerCount(
        actor: User,
        countedCents: Long,
        note: String?,
        now: Long
    ): Result<CashCount> = runCatching {
        if (countedCents < 0) {
            throw IllegalArgumentException("El efectivo contado no puede ser negativo.")
        }
        val zone = clock.zone
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val day = ReportCalculator.dayRange(today, zone)
        val cashFund = settingsRepository.settings.first().cashFundCents
        val cashSales = saleDao.getBetween(day.fromInclusive, day.toExclusive)
            .filter { it.paymentMethod == PaymentMethod.CASH && it.status == SaleStatus.COMPLETED }
            .sumOf { it.totalCents }
        val expected = SaleMath.expectedCashInDrawer(cashFund, cashSales)
        val cleanNote = note?.trim()?.takeIf { it.isNotEmpty() }

        val entity = CashCountEntity(
            createdAt = now,
            countedByUserId = actor.id,
            countedByName = actor.displayName,
            expectedCents = expected,
            countedCents = countedCents,
            differenceCents = countedCents - expected,
            note = cleanNote
        )
        val id = cashCountDao.insert(entity)
        entity.copy(id = id).toDomain()
    }
}
