package com.mssaldos.liquidaciones.ui.navigation

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import com.mssaldos.liquidaciones.domain.model.User
import com.mssaldos.liquidaciones.domain.model.UserRole
import com.mssaldos.liquidaciones.ui.components.MsConfirmDialog
import com.mssaldos.liquidaciones.ui.components.MsTopBar

/** Pestaña de la barra inferior. */
data class BottomTab(
    val route: String,
    val label: String,
    val icon: ImageVector
)

/**
 * Pestañas según el rol:
 *  - Administrador: Inicio, Inventario, Vender, Reportes, Ajustes.
 *  - Empleado: Inicio, Inventario, Vender, Verificador (sin Reportes ni Configuración).
 */
fun bottomTabsFor(role: UserRole): List<BottomTab> = when (role) {
    UserRole.ADMIN -> listOf(
        BottomTab(MsRoutes.DASHBOARD, "Inicio", Icons.Rounded.Home),
        BottomTab(MsRoutes.INVENTORY, "Inventario", Icons.Rounded.Inventory2),
        BottomTab(MsRoutes.NEW_SALE, "Vender", Icons.Rounded.PointOfSale),
        BottomTab(MsRoutes.REPORTS, "Reportes", Icons.Rounded.BarChart),
        BottomTab(MsRoutes.SETTINGS, "Ajustes", Icons.Rounded.Settings)
    )

    UserRole.EMPLOYEE -> listOf(
        BottomTab(MsRoutes.DASHBOARD, "Inicio", Icons.Rounded.Home),
        BottomTab(MsRoutes.INVENTORY, "Inventario", Icons.Rounded.Inventory2),
        BottomTab(MsRoutes.NEW_SALE, "Vender", Icons.Rounded.PointOfSale),
        BottomTab(MsRoutes.VERIFIER, "Verificador", Icons.Rounded.QrCodeScanner)
    )
}

@Composable
fun MsBottomBar(
    user: User,
    currentRoute: String,
    onNavigate: (String) -> Unit
) {
    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
    ) {
        bottomTabsFor(user.role).forEach { tab ->
            NavigationBarItem(
                selected = currentRoute == tab.route,
                onClick = { onNavigate(tab.route) },
                icon = { Icon(imageVector = tab.icon, contentDescription = tab.label) },
                label = {
                    Text(
                        text = tab.label,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                alwaysShowLabel = true,
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}

/**
 * Estructura de las pantallas principales (con barra inferior y botón de cerrar sesión).
 */
@Composable
fun TopLevelScaffold(
    user: User,
    currentRoute: String,
    onNavigate: (String) -> Unit,
    onLogout: () -> Unit,
    title: String,
    showLogo: Boolean = false,
    snackbarHostState: SnackbarHostState? = null,
    content: @Composable (PaddingValues) -> Unit
) {
    var showLogoutDialog by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            if (snackbarHostState != null) SnackbarHost(hostState = snackbarHostState)
        },
        topBar = {
            MsTopBar(
                title = title,
                showLogo = showLogo,
                actions = {
                    IconButton(onClick = { showLogoutDialog = true }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Logout,
                            contentDescription = "Cerrar sesión",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        },
        bottomBar = {
            MsBottomBar(user = user, currentRoute = currentRoute, onNavigate = onNavigate)
        }
    ) { innerPadding ->
        content(innerPadding)
    }

    if (showLogoutDialog) {
        MsConfirmDialog(
            title = "Cerrar sesión",
            text = "¿Quieres cerrar la sesión de ${user.displayName}? Tendrás que ingresar tu usuario y contraseña otra vez.",
            confirmText = "Cerrar sesión",
            onConfirm = {
                showLogoutDialog = false
                onLogout()
            },
            onDismiss = { showLogoutDialog = false }
        )
    }
}

/**
 * Estructura de las pantallas secundarias (con botón volver y sin barra inferior):
 * escanear entrada, importar Excel, verificador para el administrador, etc.
 */
@Composable
fun SecondaryScaffold(
    title: String,
    onBack: () -> Unit,
    snackbarHostState: SnackbarHostState? = null,
    content: @Composable (PaddingValues) -> Unit
) {
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = {
            if (snackbarHostState != null) SnackbarHost(hostState = snackbarHostState)
        },
        topBar = { MsTopBar(title = title, onBack = onBack) }
    ) { innerPadding ->
        content(innerPadding)
    }
}
