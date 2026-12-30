package com.mssaldos.liquidaciones.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.PointOfSale
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mssaldos.liquidaciones.domain.model.FeedbackKind
import com.mssaldos.liquidaciones.domain.model.Money
import com.mssaldos.liquidaciones.domain.model.UiFeedback
import com.mssaldos.liquidaciones.domain.model.User
import com.mssaldos.liquidaciones.domain.model.UserRole
import com.mssaldos.liquidaciones.ui.components.FeedbackBanner
import com.mssaldos.liquidaciones.ui.components.KpiCard
import com.mssaldos.liquidaciones.ui.components.MsCard
import com.mssaldos.liquidaciones.ui.components.QuickActionCard
import com.mssaldos.liquidaciones.ui.components.SectionLabel
import com.mssaldos.liquidaciones.ui.theme.MsGold
import com.mssaldos.liquidaciones.ui.theme.MsGoldLight
import com.mssaldos.liquidaciones.ui.theme.MsSizes
import com.mssaldos.liquidaciones.ui.theme.MsSpacing

/**
 * Inicio (Dashboard): ventas de hoy, stock disponible/vendido, efectivo en caja de hoy
 * (fondo de caja + ventas) y accesos rápidos según el rol.
 */
@Composable
fun DashboardScreen(
    user: User,
    onVender: () -> Unit,
    onScanEntry: () -> Unit,
    onImportExcel: () -> Unit,
    onVerifier: () -> Unit,
    onReports: () -> Unit,
    onSettings: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: DashboardViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val report = state.report

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = MsSizes.screenPadding)
            .padding(bottom = MsSpacing.xxl),
        verticalArrangement = Arrangement.spacedBy(MsSpacing.md)
    ) {
        if (state.loading) {
            Box(
                modifier = Modifier.fillMaxWidth().padding(MsSpacing.xxxl),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
        }

        if (state.error != null) {
            FeedbackBanner(feedback = UiFeedback(state.error.orEmpty(), FeedbackKind.ERROR))
        }

        if (report != null) {
            Column {
                Text(
                    text = "Hola, ${user.displayName}",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(MsSpacing.xxs))
                Text(
                    text = "${user.role.label} · Resumen de hoy",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // KPI principal: ventas de hoy
            MsCard(
                containerColor = MaterialTheme.colorScheme.surface,
                borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                contentPadding = PaddingValues(MsSpacing.xl)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        SectionLabel(text = "Ventas de hoy")
                        Spacer(modifier = Modifier.height(MsSpacing.sm))
                        Text(
                            text = Money.format(report.today.totalCents),
                            style = MaterialTheme.typography.displaySmall,
                            color = MsGoldLight,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(MsSpacing.xs))
                        Text(
                            text = "${report.today.salesCount} ventas · ${report.today.itemsCount} prendas vendidas",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(MsSpacing.xxs))
                        Text(
                            text = "Efectivo ${Money.format(report.today.cashCents)} · Transferencia ${Money.format(report.today.transferCents)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PointOfSale,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            // Stock
            Row(horizontalArrangement = Arrangement.spacedBy(MsSpacing.md)) {
                KpiCard(
                    label = "Disponibles",
                    value = report.stockAvailable.toString(),
                    caption = "En stock",
                    modifier = Modifier.weight(1f)
                )
                KpiCard(
                    label = "Vendidas",
                    value = report.stockSold.toString(),
                    caption = "Histórico",
                    modifier = Modifier.weight(1f)
                )
            }

            // Caja: fondo para dar suelto + ventas de hoy
            MsCard {
                SectionLabel(text = "Caja de hoy")
                Spacer(modifier = Modifier.height(MsSpacing.sm))
                Text(
                    text = Money.format(report.expectedCashTodayCents),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(MsSpacing.xs))
                Text(
                    text = "Fondo de caja ${Money.format(report.cashFundCents)} + ventas en efectivo de hoy ${Money.format(report.cashSalesTodayCents)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (report.transferSalesTodayCents > 0L) {
                    Spacer(modifier = Modifier.height(MsSpacing.xs))
                    Text(
                        text = "Transferencias de hoy: ${Money.format(report.transferSalesTodayCents)} (no suman a la caja de efectivo).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Spacer(modifier = Modifier.height(MsSpacing.xs))
                Text(
                    text = "Incluye el efectivo que siempre se deja en caja para dar suelto. Las ventas por transferencia no entran a la caja.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MsGold
                )
            }

            // Accesos rápidos
            SectionLabel(text = "Accesos rápidos", modifier = Modifier.padding(top = MsSpacing.xs))

            val actions = buildList {
                add(QuickAction(Icons.Rounded.PointOfSale, "Vender", "Cobrar prendas", onVender))
                add(QuickAction(Icons.Rounded.QrCodeScanner, "Registrar entrada", "Escanear etiquetas", onScanEntry))
                add(QuickAction(Icons.Rounded.Verified, "Verificador", "Consultar un código", onVerifier))
                if (user.role == UserRole.ADMIN) {
                    add(QuickAction(Icons.Rounded.UploadFile, "Importar Excel", "Cargar códigos", onImportExcel))
                    add(QuickAction(Icons.Rounded.BarChart, "Reportes", "Ventas y stock", onReports))
                    add(QuickAction(Icons.Rounded.Settings, "Configuración", "Usuarios y respaldo", onSettings))
                }
            }
            actions.chunked(2).forEach { rowActions ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MsSpacing.md)
                ) {
                    rowActions.forEach { action ->
                        QuickActionCard(
                            icon = action.icon,
                            title = action.title,
                            subtitle = action.subtitle,
                            onClick = action.onClick,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowActions.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private data class QuickAction(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val onClick: () -> Unit
)
