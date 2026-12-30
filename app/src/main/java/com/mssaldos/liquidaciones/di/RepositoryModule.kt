package com.mssaldos.liquidaciones.di

import com.mssaldos.liquidaciones.data.repository.AuthRepositoryImpl
import com.mssaldos.liquidaciones.data.repository.BackupRepositoryImpl
import com.mssaldos.liquidaciones.data.repository.CashCountRepositoryImpl
import com.mssaldos.liquidaciones.data.repository.ProductRepositoryImpl
import com.mssaldos.liquidaciones.data.repository.SaleRepositoryImpl
import com.mssaldos.liquidaciones.data.repository.SettingsRepositoryImpl
import com.mssaldos.liquidaciones.domain.repository.AuthRepository
import com.mssaldos.liquidaciones.domain.repository.BackupRepository
import com.mssaldos.liquidaciones.domain.repository.CashCountRepository
import com.mssaldos.liquidaciones.domain.repository.ProductRepository
import com.mssaldos.liquidaciones.domain.repository.SaleRepository
import com.mssaldos.liquidaciones.domain.repository.SettingsRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

/** Une las interfaces de dominio con sus implementaciones de datos. */
@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindAuthRepository(impl: AuthRepositoryImpl): AuthRepository

    @Binds
    @Singleton
    abstract fun bindProductRepository(impl: ProductRepositoryImpl): ProductRepository

    @Binds
    @Singleton
    abstract fun bindSaleRepository(impl: SaleRepositoryImpl): SaleRepository

    @Binds
    @Singleton
    abstract fun bindCashCountRepository(impl: CashCountRepositoryImpl): CashCountRepository

    @Binds
    @Singleton
    abstract fun bindBackupRepository(impl: BackupRepositoryImpl): BackupRepository

    @Binds
    @Singleton
    abstract fun bindSettingsRepository(impl: SettingsRepositoryImpl): SettingsRepository
}
