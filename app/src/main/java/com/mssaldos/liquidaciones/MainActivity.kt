package com.mssaldos.liquidaciones

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.mssaldos.liquidaciones.data.local.seed.DatabaseSeeder
import com.mssaldos.liquidaciones.ui.navigation.MsNavHost
import com.mssaldos.liquidaciones.ui.splash.SplashScreen
import com.mssaldos.liquidaciones.ui.theme.MsTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import javax.inject.Inject

/**
 * Actividad única de la app. Todo se dibuja con Jetpack Compose.
 * Al arrancar (sin internet) crea la base local si no existe y siembra los usuarios de ejemplo.
 * Primero muestra una breve animación de inicio y luego el Login.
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
                // Al rotar/recrear la actividad no se repite la animación de inicio.
                var showSplash by rememberSaveable { mutableStateOf(true) }
                if (showSplash) {
                    SplashScreen(onFinished = { showSplash = false })
                } else {
                    MsNavHost()
                }
            }
        }
    }
}
