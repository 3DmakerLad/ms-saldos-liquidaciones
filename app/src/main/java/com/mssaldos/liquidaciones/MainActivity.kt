package com.mssaldos.liquidaciones

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.mssaldos.liquidaciones.data.local.seed.DatabaseSeeder
import com.mssaldos.liquidaciones.ui.navigation.MsNavHost
import com.mssaldos.liquidaciones.ui.theme.MsTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import javax.inject.Inject

/**
 * Actividad única de la app. Todo se dibuja con Jetpack Compose.
 * Al arrancar (sin internet) crea la base local si no existe y siembra los usuarios de ejemplo.
 */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var databaseSeeder: DatabaseSeeder

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Seed inicial (admin / empleado) antes de mostrar el Login, para que los usuarios
        // siempre existan cuando la persona intenta ingresar. El seeder es idempotente.
        runBlocking(Dispatchers.IO) {
            databaseSeeder.seedIfNeeded()
        }

        setContent {
            MsTheme {
                MsNavHost()
            }
        }
    }
}
