package com.mssaldos.liquidaciones.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.time.Clock
import javax.inject.Singleton

/** Dependencias generales de la app. */
@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    /**
     * Reloj del sistema con la zona horaria local del celular.
     * Los reportes de "hoy", "semana" y "mes" usan esta zona para calcular los límites del día.
     */
    @Provides
    @Singleton
    fun provideClock(): Clock = Clock.systemDefaultZone()
}
