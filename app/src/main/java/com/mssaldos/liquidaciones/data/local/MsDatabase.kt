package com.mssaldos.liquidaciones.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import com.mssaldos.liquidaciones.data.local.dao.BackupDao
import com.mssaldos.liquidaciones.data.local.dao.ProductDao
import com.mssaldos.liquidaciones.data.local.dao.SaleDao
import com.mssaldos.liquidaciones.data.local.dao.UserDao
import com.mssaldos.liquidaciones.data.local.entity.BackupEntity
import com.mssaldos.liquidaciones.data.local.entity.ProductEntity
import com.mssaldos.liquidaciones.data.local.entity.SaleEntity
import com.mssaldos.liquidaciones.data.local.entity.SaleItemEntity
import com.mssaldos.liquidaciones.data.local.entity.UserEntity

/**
 * Base de datos local de la app (SQLite vía Room).
 * Entidades: User, Product, Sale, SaleItem y Backup.
 */
@Database(
    entities = [
        UserEntity::class,
        ProductEntity::class,
        SaleEntity::class,
        SaleItemEntity::class,
        BackupEntity::class
    ],
    version = 1,
    exportSchema = false
)
@TypeConverters(Converters::class)
abstract class MsDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun productDao(): ProductDao
    abstract fun saleDao(): SaleDao
    abstract fun backupDao(): BackupDao

    companion object {
        const val NAME = "ms_saldos.db"
    }
}
