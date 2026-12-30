package com.mssaldos.liquidaciones.ui.reports

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mssaldos.liquidaciones.domain.model.CashCount
import com.mssaldos.liquidaciones.domain.model.FeedbackKind
import com.mssaldos.liquidaciones.domain.model.Money
import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.Sale
import com.mssaldos.liquidaciones.domain.model.UiFeedback
import com.mssaldos.liquidaciones.domain.model.User
import com.mssaldos.liquidaciones.domain.usecase.reports.PeriodTotals
import com.mssaldos.liquidaciones.domain.usecase.reports.ReportSummary
import com.mssaldos.liquidaciones.ui.components.EmptyState
import com.mssaldos.liquidaciones.ui.components.FeedbackBanner
import com.mssaldos.liquidaciones.ui.components.MsCard
import com.mssaldos.liquidaciones.ui.components.MsSecondaryButton
import com.mssaldos.liquidaciones.ui.components.OriginBadge
import com.mssaldos.liquidaciones.ui.components.SectionLabel
import com.mssaldos.liquidaciones.ui.components.msTextFieldColors
import com.mssaldos.liquidaciones.ui.navigation.MsRoutes
import com.mssaldos.liquidaciones.ui.navigation.TopLevelScaffold
import com.mssaldos.liquidaciones.ui.theme.MsError
import com.mssaldos.liquidaciones.ui.theme.MsGoldContainer
import com.mssaldos.liquidaciones.ui.theme.MsGoldLight
import com.mssaldos.liquidaciones.ui.theme.MsSpacing
import com.mssaldos.liquidaciones.ui.theme.MsSuccess
import com.mssaldos.liquidaciones.ui.theme.MsSuccessContainer
import com.mssaldos.liquidaciones.ui.theme.MsWarning
import com.mssaldos.liquidaciones.ui.util.formatDate
import com.mssaldos.liquidaciones.ui.util.formatDateTime

private const val MAX_SOLD_LISTED = 100
private const val MAX_SALES_LISTED = 30
private const val MAX_COUNTS_LISTED = 10

/**
 * Reportes (solo administrador): totales de ventas por día/semana/mes/histórico, métodos de pago,
 * stock y prendas vendidas por origen, caja de hoy con arqueo e historial, ganancia estimada,
 * compartir/exportar reportes y anular ventas con motivo.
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
    val context = LocalContext.current
    var pendingCsv by remember { mutableStateOf<String?>(null) }
    var showCashDialog by remember { mutableStateOf(false) }
    var saleToVoid by remember { mutableStateOf<Sale?>(null) }

    val csvLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val csv = pendingCsv
        pendingCsv = null
        if (uri != null && csv != null) {
            val saved = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { output ->
                    output.write(csv.toByteArray(Charsets.UTF_8))
                } ?: error("No se pudo abrir el archivo.")
            }
            Toast.makeText(
                context,
                if (saved.isSuccess) "CSV guardado. Ábrelo con Excel." else "No se pudo guardar el CSV.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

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

                    // ------------------------------------------------ Compartir / exportar
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(MsSpacing.sm)
                    ) {
                        MsSecondaryButton(
                            text = "Compartir resumen",
                            onClick = {
                                val summary = viewModel.dailySummaryText()
                                if (summary != null) {
                                    val send = Intent(Intent.ACTION_SEND).apply {
                                        type = "text/plain"
                                        putExtra(Intent.EXTRA_SUBJECT, "Resumen del día · MS Saldos y Liquidaciones")
                                        putExtra(Intent.EXTRA_TEXT, summary)
                                    }
                                    context.startActivity(Intent.createChooser(send, "Compartir resumen del día"))
                                }
                            },
                            icon = Icons.Rounded.Share,
                            modifier = Modifier.weight(1f)
                        )
                        MsSecondaryButton(
                            text = "Exportar CSV",
                            onClick = {
                                viewModel.prepareCsv { csv ->
                                    pendingCsv = csv
                                    csvLauncher.launch("ms_saldos_ventas_${formatDate(System.currentTimeMillis()).replace("/", "-")}.csv")
                                }
                            },
                            icon = Icons.Rounded.Download,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    val feedback = state.feedback
                    if (feedback != null) {
                        FeedbackBanner(feedback = feedback)
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = viewModel::clearFeedback) {
                                Text(
                                    text = "Cerrar aviso",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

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
                            text = "La semana empieza el lunes. Los totales son la suma de los precios finales de venta " +
                                "de las ventas completadas (las anuladas no suman).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // ------------------------------------------------ Métodos de pago
                    MsCard(modifier = Modifier.fillMaxWidth()) {
                        SectionLabel(text = "Métodos de pago")
                        Spacer(modifier = Modifier.height(MsSpacing.sm))
                        PaymentMethodRow(
                            icon = Icons.Rounded.Payments,
                            label = "Efectivo",
                            todayCents = report.today.cashCents,
                            historyCents = report.allTime.cashCents,
                            tint = MsSuccess
                        )
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.padding(vertical = MsSpacing.xs)
                        )
                        PaymentMethodRow(
                            icon = Icons.Rounded.AccountBalance,
                            label = "Transferencia",
                            todayCents = report.today.transferCents,
                            historyCents = report.allTime.transferCents,
                            tint = MsGoldLight
                        )
                        Spacer(modifier = Modifier.height(MsSpacing.xs))
                        Text(
                            text = "Solo las ventas en efectivo suman al efectivo esperado en caja. " +
                                "Las transferencias se registran en los totales de venta, pero no entran a la caja de efectivo.",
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
                        CashLine("Ventas por transferencia de hoy (no van a caja)", Money.format(report.transferSalesTodayCents))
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
                            text = "El vuelto ya está descontado: cada venta en efectivo suma su total cobrado. " +
                                "Las transferencias no suman a la caja. El fondo de caja es el suelto que siempre queda " +
                                "en caja y se configura en Ajustes.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(MsSpacing.md))
                        MsSecondaryButton(
                            text = "Arquear caja (contar efectivo)",
                            onClick = { showCashDialog = true },
                            icon = Icons.Rounded.Payments,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    // ------------------------------------------------ Historial de arqueos
                    if (state.cashCounts.isNotEmpty()) {
                        MsCard(modifier = Modifier.fillMaxWidth()) {
                            SectionLabel(text = "Historial de arqueos de caja")
                            Spacer(modifier = Modifier.height(MsSpacing.xs))
                            state.cashCounts.take(MAX_COUNTS_LISTED).forEachIndexed { index, count ->
                                if (index > 0) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                                CashCountItem(count = count)
                            }
                            if (state.cashCounts.size > MAX_COUNTS_LISTED) {
                                Spacer(modifier = Modifier.height(MsSpacing.xs))
                                Text(
                                    text = "Mostrando los $MAX_COUNTS_LISTED arqueos más recientes de ${state.cashCounts.size}.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // ------------------------------------------------ Ganancia
                    MsCard(modifier = Modifier.fillMaxWidth()) {
                        SectionLabel(text = "Ganancia estimada")
                        Spacer(modifier = Modifier.height(MsSpacing.sm))
                        CashLine("Ganancia de hoy", Money.format(report.profitTodayCents))
                        CashLine("Ganancia histórica", Money.format(report.profitAllTimeCents))
                        Spacer(modifier = Modifier.height(MsSpacing.xs))
                        Text(
                            text = "Se calcula con las prendas que tienen costo registrado: precio final menos costo. " +
                                "Hay ${report.itemsWithCostCount} de ${report.allTime.itemsCount} prendas vendidas con costo registrado. " +
                                "Puedes registrar el costo al crear o editar una prenda en Inventario.",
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

                    // ------------------------------------------------ Ventas recientes (anular)
                    MsCard(modifier = Modifier.fillMaxWidth()) {
                        SectionLabel(text = "Ventas (${state.sales.size})")
                        Spacer(modifier = Modifier.height(MsSpacing.xs))
                        Text(
                            text = "El administrador puede anular una venta indicando el motivo. " +
                                "Las prendas vuelven al inventario como disponibles y la venta deja de sumar a los totales y a la caja.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (report.voidedSalesCount > 0) {
                            Spacer(modifier = Modifier.height(MsSpacing.xs))
                            Text(
                                text = "Ventas anuladas: ${report.voidedSalesCount} · ${Money.format(report.voidedTotalCents)} (no suman a los totales).",
                                style = MaterialTheme.typography.bodySmall,
                                color = MsError
                            )
                        }
                        Spacer(modifier = Modifier.height(MsSpacing.sm))
                        if (state.sales.isEmpty()) {
                            Text(
                                text = "Todavía no hay ventas registradas.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            state.sales.take(MAX_SALES_LISTED).forEachIndexed { index, sale ->
                                if (index > 0) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                                SaleRowItem(sale = sale, onVoid = { saleToVoid = sale })
                            }
                            if (state.sales.size > MAX_SALES_LISTED) {
                                Spacer(modifier = Modifier.height(MsSpacing.xs))
                                Text(
                                    text = "Mostrando las $MAX_SALES_LISTED ventas más recientes de ${state.sales.size}. " +
                                        "El CSV exportado incluye todas.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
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
                            OutlinedTextField(
                                value = state.searchQuery,
                                onValueChange = viewModel::setSearchQuery,
                                modifier = Modifier.fillMaxWidth(),
                                placeholder = { Text("Buscar por código, descripción o vendedor") },
                                leadingIcon = { Icon(imageVector = Icons.Rounded.Search, contentDescription = null) },
                                singleLine = true,
                                colors = msTextFieldColors(),
                                shape = MaterialTheme.shapes.medium
                            )
                            Spacer(modifier = Modifier.height(MsSpacing.xs))
                            Text(
                                text = "Ordenadas de la venta más reciente a la más antigua. " +
                                    "${state.soldFiltered.size} coinciden con la búsqueda.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(MsSpacing.xs))
                            if (state.soldFiltered.isEmpty()) {
                                Text(
                                    text = "Sin resultados para \"${state.searchQuery}\".",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else {
                                state.soldFiltered.take(MAX_SOLD_LISTED).forEachIndexed { index, row ->
                                    SoldGarmentItem(row = row)
                                    if (index < state.soldFiltered.take(MAX_SOLD_LISTED).lastIndex) {
                                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                    }
                                }
                                if (state.soldFiltered.size > MAX_SOLD_LISTED) {
                                    Spacer(modifier = Modifier.height(MsSpacing.sm))
                                    Text(
                                        text = "Mostrando las $MAX_SOLD_LISTED ventas más recientes de ${state.soldFiltered.size}. " +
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

    if (showCashDialog && state.report != null) {
        CashCountDialog(
            expectedCents = state.report?.expectedCashTodayCents ?: 0L,
            busy = state.busy,
            onDismiss = { showCashDialog = false },
            onConfirm = { countedCents, note ->
                viewModel.registerCashCount(countedCents, note)
                showCashDialog = false
            }
        )
    }

    val pendingVoid = saleToVoid
    if (pendingVoid != null) {
        VoidSaleDialog(
            sale = pendingVoid,
            busy = state.busy,
            onDismiss = { saleToVoid = null },
            onConfirm = { reason ->
                viewModel.voidSale(pendingVoid.id, reason)
                saleToVoid = null
            }
        )
    }
}

@Composable
private fun PaymentMethodRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    todayCents: Long,
    historyCents: Long,
    tint: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = MsSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint)
        Spacer(modifier = Modifier.width(MsSpacing.sm))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "Hoy ${Money.format(todayCents)} · Histórico ${Money.format(historyCents)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun CashCountItem(count: CashCount) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = MsSpacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = formatDateTime(count.createdAt),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            val (label, color) = when {
                count.isSurplus -> "Sobrante ${Money.format(count.differenceCents)}" to MsWarning
                count.isShortage -> "Faltante ${Money.format(-count.differenceCents)}" to MsError
                else -> "Cuadra exacto" to MsSuccess
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = color,
                fontWeight = FontWeight.SemiBold
            )
        }
        Spacer(modifier = Modifier.height(MsSpacing.xxs))
        Text(
            text = "Esperado ${Money.format(count.expectedCents)} · Contado ${Money.format(count.countedCents)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Contó: ${count.countedByName}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!count.note.isNullOrBlank()) {
            Text(
                text = "Observación: ${count.note}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SaleRowItem(sale: Sale, onVoid: () -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = MsSpacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Venta #${sale.id} · ${Money.format(sale.totalCents)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (sale.isVoided) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                    textDecoration = if (sale.isVoided) androidx.compose.ui.text.style.TextDecoration.LineThrough else null
                )
                Text(
                    text = "${formatDateTime(sale.createdAt)} · ${sale.paymentMethod.label} · ${sale.itemsCount} " +
                        if (sale.itemsCount == 1) "prenda" else "prendas",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "Vendedor: ${sale.sellerName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (sale.isVoided) {
                Text(
                    text = "ANULADA",
                    style = MaterialTheme.typography.labelMedium,
                    color = MsError,
                    fontWeight = FontWeight.Bold
                )
            } else {
                TextButton(onClick = onVoid) {
                    Text(
                        text = "Anular",
                        style = MaterialTheme.typography.labelLarge,
                        color = MsError
                    )
                }
            }
        }
        if (sale.isVoided) {
            Text(
                text = "Anulada por ${sale.voidedByName ?: "administrador"}" +
                    (sale.voidedAt?.let { " el ${formatDateTime(it)}" } ?: "") +
                    (sale.voidReason?.let { " · Motivo: $it" } ?: ""),
                style = MaterialTheme.typography.bodySmall,
                color = MsError
            )
        }
    }
}

@Composable
private fun CashCountDialog(
    expectedCents: Long,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Long, String?) -> Unit
) {
    var countedText by remember { mutableStateOf(Money.formatPlain(expectedCents)) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val counted = Money.parseToCents(countedText)
    val difference = counted?.let { it - expectedCents }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text("Arqueo de caja", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MsSpacing.sm)) {
                Text(
                    text = "Efectivo esperado en caja (fondo + ventas en efectivo de hoy): ${Money.format(expectedCents)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = countedText,
                    onValueChange = { countedText = it; error = null },
                    label = { Text("Efectivo contado (USD)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = msTextFieldColors(),
                    singleLine = true,
                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                if (counted == null) {
                    Text(
                        text = "Escribe un monto válido, por ejemplo 120.50",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    val (label, color) = when {
                        difference != null && difference > 0 -> "Sobrante: ${Money.format(difference)}" to MsWarning
                        difference != null && difference < 0 -> "Faltante: ${Money.format(-difference)}" to MsError
                        else -> "Cuadra exacto con lo esperado" to MsSuccess
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall,
                        color = color,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Observación (opcional)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = msTextFieldColors(),
                    singleLine = false,
                    maxLines = 3
                )
                Text(
                    text = "El arqueo queda guardado con tu nombre y la fecha. El efectivo esperado no cambia por arquear.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MsError
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (counted == null) {
                        error = "Escribe un monto válido, por ejemplo 120.50"
                    } else {
                        onConfirm(counted, note.trim().takeIf { it.isNotEmpty() })
                    }
                },
                enabled = !busy
            ) {
                Text(
                    text = "Guardar arqueo",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text(
                    text = "Cancelar",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}

@Composable
private fun VoidSaleDialog(
    sale: Sale,
    busy: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var reason by remember(sale.id) { mutableStateOf("") }
    var error by remember(sale.id) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text("Anular venta #${sale.id}", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MsSpacing.sm)) {
                Text(
                    text = "Venta del ${formatDateTime(sale.createdAt)} por ${Money.format(sale.totalCents)} " +
                        "(${sale.paymentMethod.label}). Se devolverán ${sale.itemsCount} " +
                        if (sale.itemsCount == 1) "prenda al inventario como disponible." else "prendas al inventario como disponibles.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "La venta no se borra: queda en el historial como anulada y deja de sumar a los totales y a la caja.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it; error = null },
                    label = { Text("Motivo de la anulación (obligatorio)") },
                    placeholder = { Text("Ej.: error de cobro, devolución del cliente") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = msTextFieldColors(),
                    singleLine = false,
                    maxLines = 3
                )
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MsError
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (reason.isBlank()) {
                        error = "Escribe el motivo de la anulación."
                    } else {
                        onConfirm(reason)
                    }
                },
                enabled = !busy
            ) {
                Text(
                    text = "Anular venta",
                    style = MaterialTheme.typography.labelLarge,
                    color = MsError
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !busy) {
                Text(
                    text = "Cancelar",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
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
            Text(
                text = "Efectivo ${Money.format(totals.cashCents)} · Transferencia ${Money.format(totals.transferCents)}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(MsSpacing.sm))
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
                text = if (sale.isCash) {
                    "Venta #${sale.id} · ${sale.paymentMethod.label} · efectivo recibido ${Money.format(sale.cashReceivedCents)} · vuelto ${Money.format(sale.changeCents)}"
                } else {
                    "Venta #${sale.id} · ${sale.paymentMethod.label} (no suma a la caja)"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (sale.isVoided) {
                Text(
                    text = "Venta anulada" + (sale.voidReason?.let { ": $it" } ?: ""),
                    style = MaterialTheme.typography.bodySmall,
                    color = MsError
                )
            }
        }
        val costCents = saleItem?.costCents ?: 0L
        if (costCents > 0L) {
            Text(
                text = "Costo ${Money.format(costCents)} · Ganancia ${Money.format(soldPrice - costCents)}",
                style = MaterialTheme.typography.bodySmall,
                color = if (soldPrice - costCents >= 0) MsSuccess else MsError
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
