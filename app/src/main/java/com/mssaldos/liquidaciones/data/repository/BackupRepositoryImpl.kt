package com.mssaldos.liquidaciones.data.repository

import android.content.Context
import android.database.sqlite.SQLiteConstraintException
import android.net.Uri
import android.provider.OpenableColumns
import androidx.room.withTransaction
import com.mssaldos.liquidaciones.data.backup.BackupCodec
import com.mssaldos.liquidaciones.data.backup.BackupFormatException
import com.mssaldos.liquidaciones.data.backup.BackupPayload
import com.mssaldos.liquidaciones.data.local.MsDatabase
import com.mssaldos.liquidaciones.data.local.dao.BackupDao
import com.mssaldos.liquidaciones.data.local.dao.CashCountDao
import com.mssaldos.liquidaciones.data.local.dao.PriceHistoryDao
import com.mssaldos.liquidaciones.data.local.dao.ProductDao
import com.mssaldos.liquidaciones.data.local.dao.SaleDao
import com.mssaldos.liquidaciones.data.local.dao.UserDao
import com.mssaldos.liquidaciones.data.local.entity.BackupEntity
import com.mssaldos.liquidaciones.domain.model.BackupAction
import com.mssaldos.liquidaciones.domain.model.BackupRecord
import com.mssaldos.liquidaciones.domain.model.User
import com.mssaldos.liquidaciones.domain.model.UserRole
import com.mssaldos.liquidaciones.domain.repository.BackupImportSummary
import com.mssaldos.liquidaciones.domain.repository.BackupRepository
import com.mssaldos.liquidaciones.domain.repository.SettingsRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Respaldo local en JSON.
 *
 * - Exportar/Importar usan el selector de archivos de Android (SAF): el usuario elige dónde
 *   guardar el respaldo (por ejemplo, Descargas) y desde dónde restaurarlo.
 * - Además se guarda una copia automática diaria en la carpeta interna de la app
 *   (`files/respaldos/auto_ultimo.json`), generada por WorkManager ([com.mssaldos.liquidaciones.data.work.BackupWorker]).
 * - Importar reemplaza productos, ventas y usuarios; luego la app pide iniciar sesión otra vez.
 * - Solo un administrador puede exportar o importar.
 */
@Singleton
class BackupRepositoryImpl @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: MsDatabase,
    private val userDao: UserDao,
    private val productDao: ProductDao,
    private val saleDao: SaleDao,
    private val cashCountDao: CashCountDao,
    private val priceHistoryDao: PriceHistoryDao,
    private val backupDao: BackupDao,
    private val settingsRepository: SettingsRepository,
    private val clock: Clock
) : BackupRepository {

    override fun observeBackups(): Flow<List<BackupRecord>> =
        backupDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun exportBackup(actor: User, uri: Uri): Result<BackupRecord> = runCatching {
        requireAdmin(actor)
        val payload = collectPayload()
        val json = BackupCodec.encode(payload)
        val bytes = json.toByteArray(Charsets.UTF_8)

        withContext(Dispatchers.IO) {
            val output = context.contentResolver.openOutputStream(uri, "wt")
                ?: context.contentResolver.openOutputStream(uri)
                ?: error("No se pudo abrir el archivo elegido para escribir.")
            output.use { stream ->
                stream.write(bytes)
                stream.flush()
            }
        }

        val fileName = runCatching { queryDisplayName(uri) }.getOrNull()
            ?: "ms_saldos_respaldo_${clock.millis()}.json"
        val record = BackupEntity(
            fileName = fileName,
            location = uri.toString(),
            action = BackupAction.EXPORT,
            sizeBytes = bytes.size.toLong(),
            createdAt = clock.millis(),
            createdByUserId = actor.id,
            createdByName = actor.displayName
        )
        record.copy(id = backupDao.insert(record)).toDomain()
    }

    override suspend fun importBackup(actor: User, uri: Uri): Result<BackupImportSummary> = runCatching {
        requireAdmin(actor)
        val text = withContext(Dispatchers.IO) {
            val input = context.contentResolver.openInputStream(uri)
                ?: error("No se pudo abrir el archivo elegido.")
            input.use { it.readBytes().toString(Charsets.UTF_8) }
        }
        val fileName = runCatching { queryDisplayName(uri) }.getOrNull() ?: "respaldo.json"
        restoreFromJson(text = text, actor = actor, fileName = fileName, location = uri.toString())
    }

    override suspend fun writeAutoBackup(): Result<BackupRecord> = runCatching {
        val payload = collectPayload()
        val json = BackupCodec.encode(payload)
        val bytes = json.toByteArray(Charsets.UTF_8)
        val dir = File(context.filesDir, BACKUP_DIR)
        withContext(Dispatchers.IO) {
            if (!dir.exists()) dir.mkdirs()
            val target = File(dir, AUTO_BACKUP_FILE)
            val temp = File(dir, "$AUTO_BACKUP_FILE.tmp")
            temp.writeBytes(bytes)
            if (target.exists() && !target.delete()) {
                target.writeBytes(bytes)
                temp.delete()
            } else if (!temp.renameTo(target)) {
                target.writeBytes(bytes)
                temp.delete()
            }
        }
        val record = BackupEntity(
            fileName = AUTO_BACKUP_FILE,
            location = AUTO_BACKUP_LOCATION,
            action = BackupAction.EXPORT,
            sizeBytes = bytes.size.toLong(),
            createdAt = clock.millis(),
            createdByUserId = null,
            createdByName = "Respaldo automático"
        )
        record.copy(id = backupDao.insert(record)).toDomain()
    }

    override suspend fun restoreAutoBackup(actor: User): Result<BackupImportSummary> = runCatching {
        requireAdmin(actor)
        val file = File(context.filesDir, "$BACKUP_DIR/$AUTO_BACKUP_FILE")
        if (!file.exists()) {
            throw IllegalStateException("Todavía no hay una copia automática guardada. Abre y cierra la app o exporta un respaldo.")
        }
        val text = withContext(Dispatchers.IO) { file.readText(Charsets.UTF_8) }
        restoreFromJson(
            text = text,
            actor = actor,
            fileName = AUTO_BACKUP_FILE,
            location = AUTO_BACKUP_LOCATION
        )
    }

    override suspend fun autoBackupExists(): Boolean =
        File(context.filesDir, "$BACKUP_DIR/$AUTO_BACKUP_FILE").exists()

    // ---------------------------------------------------------------- Internos

    private suspend fun collectPayload(): BackupPayload {
        val cashFund = runCatching { settingsRepository.settings.first().cashFundCents }.getOrNull()
        return BackupPayload(
            exportedAtMillis = clock.millis(),
            cashFundCents = cashFund,
            users = userDao.getAll(),
            products = productDao.getAll(),
            sales = saleDao.getAll(),
            saleItems = saleDao.getAllItems(),
            cashCounts = cashCountDao.getAll(),
            priceHistory = priceHistoryDao.getAll()
        )
    }

    private suspend fun restoreFromJson(
        text: String,
        actor: User,
        fileName: String,
        location: String
    ): BackupImportSummary {
        val payload = BackupCodec.decode(text)
        if (payload.users.none { it.role == UserRole.ADMIN && it.isActive }) {
            throw BackupFormatException("El respaldo no contiene ningún administrador activo; no se puede restaurar.")
        }

        val now = clock.millis()
        try {
            db.withTransaction {
                // Orden por llaves foráneas: primero se borra el detalle, luego ventas, prendas y usuarios.
                saleDao.deleteAllItems()
                saleDao.deleteAllSales()
                cashCountDao.deleteAll()
                priceHistoryDao.deleteAll()
                productDao.deleteAll()
                userDao.deleteAll()

                userDao.insertAll(payload.users)
                productDao.insertAll(payload.products)
                saleDao.insertAllSales(payload.sales)
                saleDao.insertSaleItems(payload.saleItems)
                cashCountDao.insertAll(payload.cashCounts)
                priceHistoryDao.restoreAll(payload.priceHistory)
            }
        } catch (e: SQLiteConstraintException) {
            throw BackupFormatException(
                "El respaldo está incompleto o tiene datos inconsistentes (códigos, prendas o ventas repetidas). No se cambió nada."
            )
        }

        if (payload.cashFundCents != null) {
            runCatching { settingsRepository.setCashFundCents(payload.cashFundCents) }
        }

        val record = BackupEntity(
            fileName = fileName,
            location = location,
            action = BackupAction.IMPORT,
            sizeBytes = text.toByteArray(Charsets.UTF_8).size.toLong(),
            createdAt = now,
            createdByUserId = actor.id,
            createdByName = actor.displayName
        )
        backupDao.insert(record)

        return BackupImportSummary(
            products = payload.products.size,
            sales = payload.sales.size,
            saleItems = payload.saleItems.size,
            users = payload.users.size
        )
    }

    private fun queryDisplayName(uri: Uri): String? {
        var name: String? = null
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) name = cursor.getString(index)
            }
        }
        return name
    }

    private fun requireAdmin(actor: User) {
        if (actor.role != UserRole.ADMIN) {
            throw SecurityException("Solo el administrador puede gestionar los respaldos.")
        }
    }

    companion object {
        const val BACKUP_DIR = "respaldos"
        const val AUTO_BACKUP_FILE = "auto_ultimo.json"
        const val AUTO_BACKUP_LOCATION = "Copia automática interna de la app"
    }
}
