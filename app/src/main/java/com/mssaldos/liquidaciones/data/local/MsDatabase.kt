package com.mssaldos.liquidaciones.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.mssaldos.liquidaciones.data.local.dao.BackupDao
import com.mssaldos.liquidaciones.data.local.dao.CashCountDao
import com.mssaldos.liquidaciones.data.local.dao.PriceHistoryDao
import com.mssaldos.liquidaciones.data.local.dao.ProductDao
import com.mssaldos.liquidaciones.data.local.dao.SaleDao
import com.mssaldos.liquidaciones.data.local.dao.UserDao
import com.mssaldos.liquidaciones.data.local.entity.BackupEntity
import com.mssaldos.liquidaciones.data.local.entity.CashCountEntity
import com.mssaldos.liquidaciones.data.local.entity.PriceHistoryEntity
import com.mssaldos.liquidaciones.data.local.entity.ProductEntity
import com.mssaldos.liquidaciones.data.local.entity.SaleEntity
import com.mssaldos.liquidaciones.data.local.entity.SaleItemEntity
import com.mssaldos.liquidaciones.data.local.entity.UserEntity

/**
 * Base de datos local de la app (SQLite vía Room).
 * Entidades: User, Product, Sale, SaleItem, CashCount y Backup.
 *
 * Versión 2: forma de pago y estado de la venta (anulada), costo de las prendas y arqueos de caja.
 */
@Database(
    entities = [
        UserEntity::class,
        ProductEntity::class,
        SaleEntity::class,
        SaleItemEntity::class,
        CashCountEntity::class,
        PriceHistoryEntity::class,
        BackupEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class MsDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun productDao(): ProductDao
    abstract fun saleDao(): SaleDao
    abstract fun cashCountDao(): CashCountDao
    abstract fun priceHistoryDao(): PriceHistoryDao
    abstract fun backupDao(): BackupDao

    companion object {
        const val NAME = "ms_saldos.db"

        /**
         * Migración 1 → 2: conserva todos los datos existentes.
         * Las ventas anteriores quedan como efectivo (CASH) y completadas (COMPLETED),
         * las prendas sin costo registrado (0) y se crea la tabla de arqueos de caja.
         */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE sales ADD COLUMN paymentMethod TEXT NOT NULL DEFAULT 'CASH'")
                db.execSQL("ALTER TABLE sales ADD COLUMN status TEXT NOT NULL DEFAULT 'COMPLETED'")
                db.execSQL("ALTER TABLE sales ADD COLUMN voidedAt INTEGER")
                db.execSQL("ALTER TABLE sales ADD COLUMN voidedByName TEXT")
                db.execSQL("ALTER TABLE sales ADD COLUMN voidReason TEXT")
                db.execSQL("ALTER TABLE products ADD COLUMN costCents INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE sale_items ADD COLUMN costCents INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cash_counts` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`createdAt` INTEGER NOT NULL, " +
                        "`countedByUserId` INTEGER NOT NULL, " +
                        "`countedByName` TEXT NOT NULL, " +
                        "`expectedCents` INTEGER NOT NULL, " +
                        "`countedCents` INTEGER NOT NULL, " +
                        "`differenceCents` INTEGER NOT NULL, " +
                        "`note` TEXT)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cash_counts_createdAt` ON `cash_counts` (`createdAt`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `price_history` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                        "`productId` INTEGER NOT NULL, " +
                        "`code` TEXT NOT NULL, " +
                        "`description` TEXT NOT NULL, " +
                        "`oldPriceCents` INTEGER NOT NULL, " +
                        "`newPriceCents` INTEGER NOT NULL, " +
                        "`source` TEXT NOT NULL, " +
                        "`changedByUserId` INTEGER, " +
                        "`changedByName` TEXT NOT NULL, " +
                        "`changedAt` INTEGER NOT NULL)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_price_history_productId` ON `price_history` (`productId`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_price_history_changedAt` ON `price_history` (`changedAt`)"
                )
            }
        }
    }
}
