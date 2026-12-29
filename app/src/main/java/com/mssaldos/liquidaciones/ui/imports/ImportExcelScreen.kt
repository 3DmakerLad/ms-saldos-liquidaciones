package com.mssaldos.liquidaciones.ui.imports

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mssaldos.liquidaciones.domain.model.FeedbackKind
import com.mssaldos.liquidaciones.domain.model.ImportRow
import com.mssaldos.liquidaciones.domain.model.ImportSummary
import com.mssaldos.liquidaciones.domain.model.Money
import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.ProductStatus
import com.mssaldos.liquidaciones.domain.model.UiFeedback
import com.mssaldos.liquidaciones.ui.components.FeedbackBanner
import com.mssaldos.liquidaciones.ui.components.MsBadge
import com.mssaldos.liquidaciones.ui.components.MsCard
import com.mssaldos.liquidaciones.ui.components.MsChoiceChip
import com.mssaldos.liquidaciones.ui.components.MsPrimaryButton
import com.mssaldos.liquidaciones.ui.components.MsSecondaryButton
import com.mssaldos.liquidaciones.ui.components.SectionLabel
import com.mssaldos.liquidaciones.ui.navigation.SecondaryScaffold
import com.mssaldos.liquidaciones.ui.theme.MsError
import com.mssaldos.liquidaciones.ui.theme.MsErrorContainer
import com.mssaldos.liquidaciones.ui.theme.MsGoldLight
import com.mssaldos.liquidaciones.ui.theme.MsGoldContainer
import com.mssaldos.liquidaciones.ui.theme.MsSpacing
import com.mssaldos.liquidaciones.ui.theme.MsSuccess
import com.mssaldos.liquidaciones.ui.theme.MsSuccessContainer
import com.mssaldos.liquidaciones.ui.theme.MsSurfaceVariant

private val FILE_MIME_TYPES = arrayOf(
    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
    "application/vnd.ms-excel",
    "text/csv",
    "text/comma-separated-values",
    "application/csv",
    "text/plain",
    "*/*"
)

private const val MAX_PREVIEW_ROWS = 300

/**
 * Importar Excel / CSV: elegir archivo, ver la vista previa validada (nuevas, existentes,
 * ya vendidas y con error) y confirmar la importación.
 */
@Composable
fun ImportExcelScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ImportExcelViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) viewModel.loadFile(uri)
    }
    val pickFile = { filePicker.launch(FILE_MIME_TYPES) }

    SecondaryScaffold(title = "Importar Excel / CSV", onBack = onBack) { innerPadding ->
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (state.phase) {
                ImportPhase.IDLE -> ImportIdleContent(
                    state = state,
                    onPickFile = pickFile,
                    onOriginChange = viewModel::setDefaultOrigin,
                    onDismissError = viewModel::dismissFatalError
                )

                ImportPhase.LOADING -> LoadingContent("Leyendo y validando el archivo…")

                ImportPhase.PREVIEW, ImportPhase.IMPORTING -> ImportPreviewContent(
                    state = state,
                    onPickFile = pickFile,
                    onOriginChange = viewModel::setDefaultOrigin,
                    onUpdateExistingChange = viewModel::setUpdateExisting,
                    onImport = viewModel::importNow,
                    onClearError = viewModel::clearActionError,
                    onReset = viewModel::reset
                )

                ImportPhase.DONE -> ImportDoneContent(
                    summary = state.summary,
                    onImportAnother = {
                        viewModel.reset()
                        pickFile()
                    },
                    onBackToInventory = onBack
                )
            }
        }
    }
}

@Composable
private fun LoadingContent(message: String) {
    Column(
        modifier = Modifier.fillMaxSize().padding(MsSpacing.xxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
        Spacer(modifier = Modifier.height(MsSpacing.md))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun ImportIdleContent(
    state: ImportExcelUiState,
    onPickFile: () -> Unit,
    onOriginChange: (Origin) -> Unit,
    onDismissError: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = MsSpacing.lg)
            .padding(bottom = MsSpacing.xxl),
        verticalArrangement = Arrangement.spacedBy(MsSpacing.md)
    ) {
        if (state.fatalError != null) {
            FeedbackBanner(feedback = UiFeedback(state.fatalError, FeedbackKind.ERROR))
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                MsSecondaryButton(text = "Entendido", onClick = onDismissError)
            }
        }

        MsCard {
            SectionLabel(text = "Archivo de entrada")
            Spacer(modifier = Modifier.height(MsSpacing.sm))
            Text(
                text = "Sube un Excel (.xlsx) o un CSV con una prenda por fila. Cada fila se registra " +
                    "como una prenda individual con su propio código de barras.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(MsSpacing.md))
            Text(
                text = "La primera fila debe tener estos encabezados:",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(MsSpacing.sm))
            ExampleTable()

            Spacer(modifier = Modifier.height(MsSpacing.md))
            Text(
                text = "• codigo: obligatorio y único (código de la etiqueta).\n" +
                    "• descripcion: obligatoria.\n" +
                    "• precio_base: obligatorio, en dólares (ej.: 35.00).\n" +
                    "• origen (opcional): \"MS Store\" o \"Redi Store\". Si falta o está vacío, se usa el origen por defecto.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(MsSpacing.sm))
            Text(
                text = "CSV: separado por coma, punto y coma o tabulador. Excel antiguo (.xls): ábrelo y guárdalo como .xlsx o .csv.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        MsCard {
            SectionLabel(text = "Origen por defecto")
            Spacer(modifier = Modifier.height(MsSpacing.xs))
            Text(
                text = "Se usa en las filas que no traen la columna origen.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(MsSpacing.sm))
            Row(horizontalArrangement = Arrangement.spacedBy(MsSpacing.sm)) {
                Origin.entries.forEach { origin ->
                    MsChoiceChip(
                        text = origin.label,
                        selected = state.defaultOrigin == origin,
                        onClick = { onOriginChange(origin) }
                    )
                }
            }
        }

        MsCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
            SectionLabel(text = "Qué pasa al importar")
            Spacer(modifier = Modifier.height(MsSpacing.sm))
            Text(
                text = "• Código nuevo → se registra como Disponible.\n" +
                    "• Código ya registrado y Disponible → se omite, o se actualiza si activas la opción en la vista previa.\n" +
                    "• Código ya vendido → nunca se modifica.\n" +
                    "• Fila con errores → no se importa y se muestra el motivo.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        MsPrimaryButton(
            text = "Elegir archivo Excel o CSV",
            onClick = onPickFile,
            icon = Icons.Rounded.UploadFile,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun ExampleTable() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp))
            .padding(MsSpacing.sm)
    ) {
        Row(modifier = Modifier.fillMaxWidth()) {
            listOf("codigo", "descripcion", "precio_base", "origen").forEach { header ->
                Text(
                    text = header,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontFamily = FontFamily.Monospace,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        Spacer(modifier = Modifier.height(MsSpacing.xs))
        listOf(
            listOf("MSA001", "Casaca jean M", "35.00", "MS Store"),
            listOf("MSA002", "Polo negro L", "18.50", "Redi Store")
        ).forEach { row ->
            Row(modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                row.forEach { cell ->
                    Text(
                        text = cell,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontFamily = FontFamily.Monospace,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ImportPreviewContent(
    state: ImportExcelUiState,
    onPickFile: () -> Unit,
    onOriginChange: (Origin) -> Unit,
    onUpdateExistingChange: (Boolean) -> Unit,
    onImport: () -> Unit,
    onClearError: () -> Unit,
    onReset: () -> Unit
) {
    val preview = state.preview
    val importing = state.phase == ImportPhase.IMPORTING

    if (preview == null) {
        LoadingContent("Actualizando vista previa…")
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(
            start = MsSpacing.lg,
            end = MsSpacing.lg,
            bottom = MsSpacing.xxl
        ),
        verticalArrangement = Arrangement.spacedBy(MsSpacing.sm)
    ) {
        item {
            MsCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.width(MsSpacing.sm))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = preview.fileName,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${preview.totalRows} filas leídas",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(MsSpacing.md))
                PreviewCounts(preview.newRows.size, preview.existingAvailableRows.size, preview.existingSoldRows.size, preview.invalidRows.size)

                Spacer(modifier = Modifier.height(MsSpacing.md))
                Text(
                    text = "ORIGEN POR DEFECTO (filas sin origen)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(MsSpacing.xs))
                Row(horizontalArrangement = Arrangement.spacedBy(MsSpacing.sm)) {
                    Origin.entries.forEach { origin ->
                        MsChoiceChip(
                            text = origin.label,
                            selected = state.defaultOrigin == origin,
                            onClick = { if (!importing) onOriginChange(origin) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(MsSpacing.md))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Actualizar prendas existentes",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Si está desactivado, los códigos ya registrados se omiten. Solo se actualizan prendas Disponibles (nunca las vendidas).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Spacer(modifier = Modifier.width(MsSpacing.sm))
                    Switch(
                        checked = state.updateExisting,
                        onCheckedChange = onUpdateExistingChange,
                        enabled = !importing,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        }

        if (state.actionError != null) {
            item {
                FeedbackBanner(feedback = UiFeedback(state.actionError, FeedbackKind.ERROR))
            }
        }

        if (state.updateExisting && preview.existingAvailableRows.isNotEmpty()) {
            item {
                FeedbackBanner(
                    feedback = UiFeedback(
                        "Se actualizarán ${preview.existingAvailableRows.size} prendas existentes con los datos del archivo.",
                        FeedbackKind.INFO
                    )
                )
            }
        }

        item {
            SectionLabel(
                text = "Vista previa",
                modifier = Modifier.padding(top = MsSpacing.xs)
            )
        }

        val visibleRows = preview.rows.take(MAX_PREVIEW_ROWS)
        items(items = visibleRows, key = { it.rowNumber }) { row ->
            ImportRowCard(row = row)
        }

        if (preview.rows.size > MAX_PREVIEW_ROWS) {
            item {
                Text(
                    text = "Mostrando las primeras $MAX_PREVIEW_ROWS filas de ${preview.rows.size}. " +
                        "Todas las filas se procesan al importar.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        item {
            val newCount = preview.newRows.size
            val updateCount = if (state.updateExisting) preview.existingAvailableRows.size else 0
            val buttonText = when {
                newCount == 0 && updateCount == 0 -> "No hay filas para importar"
                updateCount == 0 -> "Importar $newCount prendas nuevas"
                newCount == 0 -> "Actualizar $updateCount prendas existentes"
                else -> "Importar $newCount nuevas y actualizar $updateCount"
            }
            Column(
                modifier = Modifier.padding(top = MsSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(MsSpacing.sm)
            ) {
                MsPrimaryButton(
                    text = buttonText,
                    onClick = onImport,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = preview.canImport(state.updateExisting) && !importing,
                    loading = importing
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MsSpacing.sm)
                ) {
                    MsSecondaryButton(
                        text = "Elegir otro archivo",
                        onClick = onPickFile,
                        enabled = !importing,
                        modifier = Modifier.weight(1f)
                    )
                    MsSecondaryButton(
                        text = "Descartar",
                        onClick = onReset,
                        enabled = !importing,
                        modifier = Modifier.weight(1f)
                    )
                }
                if (state.actionError != null) {
                    MsSecondaryButton(
                        text = "Cerrar aviso",
                        onClick = onClearError,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewCounts(newCount: Int, existingAvailable: Int, existingSold: Int, invalid: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(MsSpacing.xs)) {
        Row(horizontalArrangement = Arrangement.spacedBy(MsSpacing.xs)) {
            CountBadge("Nuevas", newCount, MsSuccessContainer, MsSuccess, Modifier.weight(1f))
            CountBadge("Existentes", existingAvailable, MsGoldContainer, MsGoldLight, Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(MsSpacing.xs)) {
            CountBadge("Ya vendidas", existingSold, MsSurfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, Modifier.weight(1f))
            CountBadge("Con errores", invalid, MsErrorContainer, MsError, Modifier.weight(1f))
        }
    }
}

@Composable
private fun CountBadge(label: String, count: Int, background: Color, foreground: Color, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier
            .background(background, RoundedCornerShape(12.dp))
            .padding(horizontal = MsSpacing.sm, vertical = MsSpacing.sm),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = count.toString(),
            style = MaterialTheme.typography.titleLarge,
            color = foreground
        )
        Spacer(modifier = Modifier.width(MsSpacing.xs))
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = foreground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ImportRowCard(row: ImportRow) {
    MsCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(MsSpacing.md),
        borderColor = if (row.isValid) MaterialTheme.colorScheme.outlineVariant else MsError.copy(alpha = 0.5f)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = "Fila ${row.rowNumber}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f)
            )
            when {
                !row.isValid -> MsBadge("Error", MsErrorContainer, MsError)
                row.isNew -> MsBadge("Nueva", MsSuccessContainer, MsSuccess)
                row.duplicateStatus == ProductStatus.AVAILABLE -> MsBadge("Existente", MsGoldContainer, MsGoldLight)
                row.duplicateStatus == ProductStatus.SOLD -> MsBadge("Ya vendida · se omite", MsErrorContainer, MsError)
                else -> MsBadge("Existente", MsGoldContainer, MsGoldLight)
            }
        }
        Spacer(modifier = Modifier.height(MsSpacing.xs))
        Text(
            text = row.description.ifBlank { "(sin descripción)" },
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(MsSpacing.xxs))
        Text(
            text = buildString {
                append("Código: ")
                append(row.code.ifBlank { "(vacío)" })
                append("  ·  Precio: ")
                append(row.basePriceCents?.let { Money.format(it) } ?: "—")
                append("  ·  Origen: ")
                append(row.origin?.label ?: "—")
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (row.isExisting && row.isValid) {
            Spacer(modifier = Modifier.height(MsSpacing.xxs))
            Text(
                text = if (row.duplicateStatus == ProductStatus.AVAILABLE) {
                    "Ya existe y está Disponible: se actualiza solo si activas \"Actualizar prendas existentes\"."
                } else {
                    "Ya fue vendida: se omite para proteger el historial de ventas."
                },
                style = MaterialTheme.typography.bodySmall,
                color = if (row.duplicateStatus == ProductStatus.AVAILABLE) MsGoldLight else MsError
            )
        }
        if (row.errors.isNotEmpty()) {
            Spacer(modifier = Modifier.height(MsSpacing.xs))
            row.errors.forEach { error ->
                Text(
                    text = "• $error",
                    style = MaterialTheme.typography.bodySmall,
                    color = MsError,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun ImportDoneContent(
    summary: ImportSummary?,
    onImportAnother: () -> Unit,
    onBackToInventory: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = MsSpacing.lg)
            .padding(bottom = MsSpacing.xxl),
        verticalArrangement = Arrangement.spacedBy(MsSpacing.md)
    ) {
        MsCard(modifier = Modifier.fillMaxWidth(), borderColor = MsSuccess.copy(alpha = 0.45f)) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MsSuccess,
                    modifier = Modifier.size(56.dp)
                )
                Spacer(modifier = Modifier.height(MsSpacing.sm))
                Text(
                    text = "Importación completada",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(MsSpacing.xs))
                Text(
                    text = "Las prendas nuevas ya están disponibles para vender en el inventario.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            if (summary != null) {
                Spacer(modifier = Modifier.height(MsSpacing.lg))
                SummaryLine("Prendas nuevas registradas", summary.inserted, MsSuccess)
                SummaryLine("Prendas existentes actualizadas", summary.updated, MsGoldLight)
                SummaryLine("Omitidas por estar vendidas", summary.skippedSold, MaterialTheme.colorScheme.onSurfaceVariant)
                SummaryLine("Omitidas por ya existir", summary.skippedExisting, MaterialTheme.colorScheme.onSurfaceVariant)
                SummaryLine("Filas con errores (no importadas)", summary.invalid, if (summary.invalid > 0) MsError else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        MsPrimaryButton(
            text = "Importar otro archivo",
            onClick = onImportAnother,
            icon = Icons.Rounded.UploadFile,
            modifier = Modifier.fillMaxWidth()
        )
        MsSecondaryButton(
            text = "Volver al inventario",
            onClick = onBackToInventory,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun SummaryLine(label: String, value: Int, valueColor: Color) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = MsSpacing.xs),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value.toString(),
            style = MaterialTheme.typography.titleMedium,
            color = valueColor
        )
    }
}
