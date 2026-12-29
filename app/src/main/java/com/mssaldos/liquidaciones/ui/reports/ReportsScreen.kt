package com.mssaldos.liquidaciones.ui.reports

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mssaldos.liquidaciones.domain.model.FeedbackKind
import com.mssaldos.liquidaciones.domain.model.Money
import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.UiFeedback
import com.mssaldos.liquidaciones.domain.model.User
import com.mssaldos.liquidaciones.domain.usecase.reports.PeriodTotals
import com.mssaldos.liquidaciones.domain.usecase.reports.ReportSummary
import com.mssaldos.liquidaciones.ui.components.EmptyState
import com.mssaldos.liquidaciones.ui.components.FeedbackBanner
import com.mssaldos.liquidaciones.ui.components.MsCard
import com.mssaldos.liquidaciones.ui.components.OriginBadge
import com.mssaldos.liquidaciones.ui.components.SectionLabel
import com.mssaldos.liquidaciones.ui.navigation.MsRoutes
import com.mssaldos.liquidaciones.ui.navigation.TopLevelScaffold
import com.mssaldos.liquidaciones.ui.theme.MsError
import com.mssaldos.liquidaciones.ui.theme.MsGoldLight
import com.mssaldos.liquidaciones.ui.theme.MsSpacing
import com.mssaldos.liquidaciones.ui.theme.MsSuccess
import com.mssaldos.liquidaciones.ui.util.formatDateTime

private const val MAX_SOLD_LISTED = 100

/**
 * Reportes (solo administrador): totales de ventas por día/semana/mes/histórico, stock y prendas
 * vendidas por origen, listado de prendas vendidas y estado de caja de hoy.
 */
@Composable
fun ReportsScreen(
    user: User,
    onNavigate: (String) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReportsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    TopLevelScaffold(
        user = user,
        currentRoute = MsRoutes.REPORTS,
        onNavigate = onNavigate,
        onLogout = onLogout,
        title = "Reportes"
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MsSpacing.lg)
                .padding(bottom = MsSpacing.xxxl),
            verticalArrangement = Arrangement.spacedBy(MsSpacing.md)
        ) {
            when {
                state.loading -> {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(MsSpacing.xxxl),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                state.error != null -> {
                    FeedbackBanner(feedback = UiFeedback(state.error.orEmpty(), FeedbackKind.ERROR))
                }

                state.report != null -> {
                    val report = state.report ?: return@Column
                    Text(
                        text = "Resumen en dólares (USD) con los datos guardados en este celular. Se actualiza automáticamente.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // ------------------------------------------------ Períodos
                    MsCard(modifier = Modifier.fillMaxWidth()) {
                        SectionLabel(text = "Ventas por período")
                        Spacer(modifier = Modifier.height(MsSpacing.xs))
                        PeriodRow("Hoy", report.today, highlight = true)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        PeriodRow("Esta semana", report.week)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        PeriodRow("Este mes", report.month)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        PeriodRow("Histórico (total)", report.allTime)
                        Spacer(modifier = Modifier.height(MsSpacing.xs))
                        Text(
                            text = "La semana empieza el lunes. Los totales son la suma de los precios finales de venta.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // ------------------------------------------------ Caja
                    MsCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                    ) {
                        SectionLabel(text = "Caja de hoy")
                        Spacer(modifier = Modifier.height(MsSpacing.sm))
                        Text(
                            text = Money.format(report.expectedCashTodayCents),
                            style = MaterialTheme.typography.displaySmall,
                            color = MsGoldLight
                        )
                        Text(
                            text = "Efectivo esperado en caja al terminar el día",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(MsSpacing.md))
                        CashLine("Fondo de caja (suelto base)", Money.format(report.cashFundCents))
                        CashLine("Ventas en efectivo de hoy", Money.format(report.cashSalesTodayCents))
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(vertical = MsSpacing.xs)
                        )
                        CashLine(
                            label = "Efectivo esperado en caja",
                            value = Money.format(report.expectedCashTodayCents),
                            emphasize = true
                        )
                        Spacer(modifier = Modifier.height(MsSpacing.sm))
                        Text(
                            text = "Todas las ventas del MVP son en efectivo. El vuelto ya está descontado: " +
                                "cada venta suma su total cobrado. El fondo de caja es el suelto que siempre queda en caja " +
                                "y se configura en Ajustes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // ------------------------------------------------ Stock
                    MsCard(modifier = Modifier.fillMaxWidth()) {
                        SectionLabel(text = "Stock por origen")
                        Spacer(modifier = Modifier.height(MsSpacing.sm))
                        Origin.entries.forEach { origin ->
                            OriginStockRow(
                                origin = origin,
                                available = report.availableByOrigin[origin] ?: 0,
                                sold = report.soldByOrigin[origin] ?: 0
                            )
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(vertical = MsSpacing.sm)
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "TOTAL DE PRENDAS REGISTRADAS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${report.stockTotal} prendas",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "${report.stockAvailable} disponibles",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MsSuccess,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "${report.stockSold} vendidas",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // ------------------------------------------------ Ventas por origen
                    MsCard(modifier = Modifier.fillMaxWidth()) {
                        SectionLabel(text = "Ventas por origen")
                        Spacer(modifier = Modifier.height(MsSpacing.xs))
                        Text(
                            text = "Histórico de prendas vendidas según el origen de la ropa.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(MsSpacing.sm))
                        Origin.entries.forEach { origin ->
                            val totals = report.salesByOrigin[origin]
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = MsSpacing.xs),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = origin.label,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${totals?.itemsCount ?: 0} prendas vendidas",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = Money.format(totals?.totalCents ?: 0L),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if ((totals?.totalCents ?: 0L) > 0) MsGoldLight else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(vertical = MsSpacing.xs)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = MsSpacing.xs),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "TOTAL HISTÓRICO",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = Money.format(report.salesByOrigin.values.sumOf { it.totalCents }),
                                style = MaterialTheme.typography.titleLarge,
                                color = MsGoldLight
                            )
                        }
                    }

                    // ------------------------------------------------ Prendas vendidas
                    MsCard(modifier = Modifier.fillMaxWidth()) {
                        SectionLabel(text = "Prendas vendidas (${state.soldGarments.size})")
                        Spacer(modifier = Modifier.height(MsSpacing.xs))
                        if (state.soldGarments.isEmpty()) {
                            EmptyState(
                                icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                                title = "Todavía no hay prendas vendidas",
                                subtitle = "Cuando confirmes una venta, cada prenda aparecerá aquí con su precio final y vendedor.",
                                modifier = Modifier.padding(vertical = 4.dp)
                            )
                        } else {
                            Text(
                                text = "Ordenadas de la venta más reciente a la más antigua.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(MsSpacing.xs))
                            state.soldGarments.take(MAX_SOLD_LISTED).forEachIndexed { index, row ->
                                SoldGarmentItem(row = row)
                                if (index < state.soldGarments.take(MAX_SOLD_LISTED).lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                            if (state.soldGarments.size > MAX_SOLD_LISTED) {
                                Spacer(modifier = Modifier.height(MsSpacing.sm))
                                Text(
                                    text = "Mostrando las $MAX_SOLD_LISTED ventas más recientes de ${state.soldGarments.size}. " +
                                        "Los totales de arriba incluyen todas.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PeriodRow(label: String, totals: PeriodTotals, highlight: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = MsSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${totals.salesCount} ${if (totals.salesCount == 1) "venta" else "ventas"} · " +
                    "${totals.itemsCount} ${if (totals.itemsCount == 1) "prenda" else "prendas"}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = Money.format(totals.totalCents),
            style = MaterialTheme.typography.titleLarge,
            color = if (highlight) MsGoldLight else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CashLine(label: String, value: String, emphasize: Boolean = false) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = MsSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = if (emphasize) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
            color = if (emphasize) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = if (emphasize) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
            color = if (emphasize) MsGoldLight else MaterialTheme.colorScheme.onSurface,
            fontWeight = if (emphasize) FontWeight.Bold else FontWeight.Normal
        )
    }
}

@Composable
private fun OriginStockRow(origin: Origin, available: Int, sold: Int) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = MsSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.weight(1f)) {
            OriginBadge(origin = origin)
        }
        Text(
            text = "$available disponibles",
            style = MaterialTheme.typography.bodyMedium,
            color = if (available > 0) MsSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.width(MsSpacing.md))
        Text(
            text = "$sold vendidas",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SoldGarmentItem(row: SoldGarmentRow) {
    val product = row.product
    val saleItem = row.saleItem
    val sale = row.sale
    val soldPrice = row.soldPriceCents ?: product.basePriceCents
    val adjusted = saleItem?.priceChanged == true || soldPrice != product.basePriceCents

    Column(modifier = Modifier.fillMaxWidth().padding(vertical = MsSpacing.sm)) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product.description,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(MsSpacing.xxs))
                Text(
                    text = "Código: ${product.code}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(MsSpacing.sm))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = Money.format(soldPrice),
                    style = MaterialTheme.typography.titleMedium,
                    color = if (adjusted) MsGoldLight else MaterialTheme.colorScheme.onSurface
                )
                if (adjusted) {
                    Text(
                        text = "Base: ${Money.format(product.basePriceCents)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(MsSpacing.xs))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OriginBadge(origin = product.origin)
            Spacer(modifier = Modifier.width(MsSpacing.sm))
            Text(
                text = "Vendida: ${formatDateTime(row.soldAt)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(MsSpacing.xxs))
        Text(
            text = "Vendedor: ${sale?.sellerName ?: "No disponible"}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (sale != null) {
            Text(
                text = "Venta #${sale.id} · efectivo recibido ${Money.format(sale.cashReceivedCents)} · vuelto ${Money.format(sale.changeCents)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (saleItem?.priceChanged == true) {
            Text(
                text = "Precio ajustado en la venta por ${saleItem.priceChangedByName ?: "usuario"}: " +
                    "${Money.format(saleItem.basePriceCents)} → ${Money.format(saleItem.salePriceCents)}",
                style = MaterialTheme.typography.bodySmall,
                color = MsGoldLight
            )
        }
    }
}
