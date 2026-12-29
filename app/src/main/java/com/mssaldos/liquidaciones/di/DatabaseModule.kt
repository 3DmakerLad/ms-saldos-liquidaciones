package com.mssaldos.liquidaciones.di

import android.content.Context
import androidx.room.Room
import com.mssaldos.liquidaciones.data.local.MsDatabase
import com.mssaldos.liquidaciones.data.local.dao.BackupDao
import com.mssaldos.liquidaciones.data.local.dao.ProductDao
import com.mssaldos.liquidaciones.data.local.dao.SaleDao
import com.mssaldos.liquidaciones.data.local.dao.UserDao
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Provee la base de datos Room y sus DAOs. */
@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): MsDatabase =
        Room.databaseBuilder(context, MsDatabase::class.java, MsDatabase.NAME)
            // Version 1 del MVP: si en el futuro cambia el esquema se agregan migraciones explícitas.
            .fallbackToDestructiveMigration()
            .build()

    @Provides
    fun provideUserDao(db: MsDatabase): UserDao = db.userDao()

    @Provides
    fun provideProductDao(db: MsDatabase): ProductDao = db.productDao()

    @Provides
    fun provideSaleDao(db: MsDatabase): SaleDao = db.saleDao()

    @Provides
    fun provideBackupDao(db: MsDatabase): BackupDao = db.backupDao()
}
