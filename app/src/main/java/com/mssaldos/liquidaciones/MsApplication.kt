package com.mssaldos.liquidaciones

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.mssaldos.liquidaciones.data.work.BackupWorker
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

/**
 * Aplicación Hilt: crea el contenedor de dependencias al arrancar y programa el respaldo
 * automático diario con WorkManager (copia local, sin internet).
 */
@HiltAndroidApp
class MsApplication : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        BackupWorker.schedule(this)
    }
}
