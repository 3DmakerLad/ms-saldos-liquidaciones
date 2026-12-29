package com.mssaldos.liquidaciones.domain.repository

import android.net.Uri
import com.mssaldos.liquidaciones.domain.model.BackupRecord
import com.mssaldos.liquidaciones.domain.model.User
import kotlinx.coroutines.flow.Flow

/** Resumen de un respaldo restaurado. */
data class BackupImportSummary(
    val products: Int,
    val sales: Int,
    val saleItems: Int,
    val users: Int
)

/**
 * Respaldo local de la base de datos en JSON legible (exportar / importar).
 * Todas las operaciones requieren un administrador y se registran en la tabla `backups`.
 */
interface BackupRepository {

    fun observeBackups(): Flow<List<BackupRecord>>

    /** Exporta toda la base a un archivo JSON en la ubicación elegida por el usuario (SAF). */
    suspend fun exportBackup(actor: User, uri: Uri): Result<BackupRecord>

    /** Restaura la base desde un archivo JSON. Reemplaza productos, ventas y usuarios. */
    suspend fun importBackup(actor: User, uri: Uri): Result<BackupImportSummary>

    /** Copia automática diaria en la carpeta interna de la app (WorkManager). */
    suspend fun writeAutoBackup(): Result<BackupRecord>

    /** Restaura la última copia automática interna. */
    suspend fun restoreAutoBackup(actor: User): Result<BackupImportSummary>

    suspend fun autoBackupExists(): Boolean
}
