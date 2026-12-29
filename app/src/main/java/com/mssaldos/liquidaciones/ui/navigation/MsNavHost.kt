package com.mssaldos.liquidaciones.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.mssaldos.liquidaciones.domain.model.UserRole
import com.mssaldos.liquidaciones.ui.auth.LoginScreen
import com.mssaldos.liquidaciones.ui.dashboard.DashboardScreen
import com.mssaldos.liquidaciones.ui.entry.ScanEntryScreen
import com.mssaldos.liquidaciones.ui.imports.ImportExcelScreen
import com.mssaldos.liquidaciones.ui.inventory.InventoryScreen
import com.mssaldos.liquidaciones.ui.reports.ReportsScreen
import com.mssaldos.liquidaciones.ui.sale.NewSaleScreen
import com.mssaldos.liquidaciones.ui.session.SessionViewModel
import com.mssaldos.liquidaciones.ui.settings.SettingsScreen
import com.mssaldos.liquidaciones.ui.verifier.VerifierScreen

/**
 * Navegación principal de "MS Saldos y Liquidaciones".
 *
 * - La app arranca siempre en Login (la sesión vive en memoria: al cerrar la app se pide login otra vez).
 * - Pestañas inferiores:
 *     Administrador: Inicio · Inventario · Vender · Reportes · Ajustes
 *     Empleado:      Inicio · Inventario · Vender · Verificador
 * - Rutas solo para administrador (Reportes, Configuración, Importar Excel): si un empleado llega
 *   a intentar abrirlas, se le redirige a Inicio. Los repositorios vuelven a validar el rol.
 * - Al cerrar sesión o restaurar un respaldo (usuario = null), se limpia la pila y se vuelve a Login.
 */
@Composable
fun MsNavHost(
    navController: NavHostController = rememberNavController(),
    sessionViewModel: SessionViewModel = hiltViewModel()
) {
    val user by sessionViewModel.currentUser.collectAsStateWithLifecycle()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: MsRoutes.LOGIN

    val logout: () -> Unit = { sessionViewModel.logout() }

    /** Cambia entre pestañas inferiores conservando el estado de cada pestaña. */
    val navigateToTab: (String) -> Unit = { route ->
        navController.navigate(route) {
            popUpTo(MsRoutes.DASHBOARD) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    // Sin sesión (logout manual, respaldo restaurado o sesión vencida) → siempre a Login.
    LaunchedEffect(user?.id, currentRoute) {
        if (user == null && currentRoute != MsRoutes.LOGIN) {
            navController.navigate(MsRoutes.LOGIN) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = MsRoutes.LOGIN
    ) {
        composable(MsRoutes.LOGIN) {
            LoginScreen(
                onLoggedIn = {
                    navController.navigate(MsRoutes.DASHBOARD) {
                        popUpTo(MsRoutes.LOGIN) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(MsRoutes.DASHBOARD) {
            val current = user ?: return@composable
            DashboardScreen(
                user = current,
                onVender = { navigateToTab(MsRoutes.NEW_SALE) },
                onScanEntry = { navController.navigate(MsRoutes.SCAN_ENTRY) },
                onImportExcel = {
                    if (current.role == UserRole.ADMIN) navController.navigate(MsRoutes.IMPORT_EXCEL)
                },
                onVerifier = { navigateToTab(MsRoutes.VERIFIER) },
                onReports = { navigateToTab(MsRoutes.REPORTS) },
                onSettings = { navigateToTab(MsRoutes.SETTINGS) }
            )
        }

        composable(MsRoutes.INVENTORY) {
            val current = user ?: return@composable
            InventoryScreen(
                user = current,
                onNavigate = navigateToTab,
                onLogout = logout,
                onScanEntry = { navController.navigate(MsRoutes.SCAN_ENTRY) },
                onImportExcel = {
                    if (current.role == UserRole.ADMIN) navController.navigate(MsRoutes.IMPORT_EXCEL)
                }
            )
        }

        composable(MsRoutes.SCAN_ENTRY) {
            if (user == null) return@composable
            ScanEntryScreen(onBack = { navController.popBackStack() })
        }

        composable(MsRoutes.IMPORT_EXCEL) {
            val current = user
            if (current?.role == UserRole.ADMIN) {
                ImportExcelScreen(onBack = { navController.popBackStack() })
            } else if (current != null) {
                // Empleado: no tiene acceso a la importación masiva.
                LaunchedEffect(current.id) {
                    navController.navigate(MsRoutes.DASHBOARD) {
                        popUpTo(MsRoutes.DASHBOARD) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
        }

        composable(MsRoutes.VERIFIER) {
            val current = user ?: return@composable
            VerifierScreen(
                user = current,
                onNavigate = navigateToTab,
                onLogout = logout
            )
        }

        composable(MsRoutes.NEW_SALE) {
            val current = user ?: return@composable
            NewSaleScreen(
                user = current,
                onNavigate = navigateToTab,
                onLogout = logout
            )
        }

        composable(MsRoutes.REPORTS) {
            val current = user
            if (current?.role == UserRole.ADMIN) {
                ReportsScreen(
                    user = current,
                    onNavigate = navigateToTab,
                    onLogout = logout
                )
            } else if (current != null) {
                LaunchedEffect(current.id) {
                    navController.navigate(MsRoutes.DASHBOARD) {
                        popUpTo(MsRoutes.DASHBOARD) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
        }

        composable(MsRoutes.SETTINGS) {
            val current = user
            if (current?.role == UserRole.ADMIN) {
                SettingsScreen(
                    user = current,
                    onNavigate = navigateToTab,
                    onLogout = logout
                )
            } else if (current != null) {
                LaunchedEffect(current.id) {
                    navController.navigate(MsRoutes.DASHBOARD) {
                        popUpTo(MsRoutes.DASHBOARD) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
        }
    }
}
