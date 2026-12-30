package com.mssaldos.liquidaciones.ui.inventory

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Inventory2
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mssaldos.liquidaciones.domain.model.Money
import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.Product
import com.mssaldos.liquidaciones.domain.model.ProductStatus
import com.mssaldos.liquidaciones.domain.model.User
import com.mssaldos.liquidaciones.domain.model.UserRole
import com.mssaldos.liquidaciones.ui.components.EmptyState
import com.mssaldos.liquidaciones.ui.components.FeedbackBanner
import com.mssaldos.liquidaciones.ui.components.MsBadge
import com.mssaldos.liquidaciones.ui.components.MsCard
import com.mssaldos.liquidaciones.ui.components.MsChoiceChip
import com.mssaldos.liquidaciones.ui.components.MsConfirmDialog
import com.mssaldos.liquidaciones.ui.components.MsSecondaryButton
import com.mssaldos.liquidaciones.ui.components.OriginBadge
import com.mssaldos.liquidaciones.ui.components.ProductStatusBadge
import com.mssaldos.liquidaciones.ui.components.SectionLabel
import com.mssaldos.liquidaciones.ui.components.msTextFieldColors
import com.mssaldos.liquidaciones.ui.labels.LabelPdf
import com.mssaldos.liquidaciones.ui.navigation.MsRoutes
import com.mssaldos.liquidaciones.ui.navigation.SecondaryScaffold
import com.mssaldos.liquidaciones.ui.navigation.TopLevelScaffold
import com.mssaldos.liquidaciones.ui.theme.MsSpacing
import com.mssaldos.liquidaciones.ui.theme.MsSuccess
import com.mssaldos.liquidaciones.ui.util.formatDate
import com.mssaldos.liquidaciones.ui.util.formatDateTime

/**
 * Inventario: lista de prendas con búsqueda y filtros por estado y origen.
 * El empleado solo consulta; el administrador además puede editar o eliminar prendas disponibles
 * y cargar prendas por Excel/CSV.
 */
@Composable
fun InventoryScreen(
    user: User,
    onNavigate: (String) -> Unit,
    onLogout: () -> Unit,
    onScanEntry: () -> Unit,
    onImportExcel: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: InventoryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var deletingProduct by remember { mutableStateOf<Product?>(null) }
    var showHistory by remember { mutableStateOf(false) }
    val isAdmin = user.role == UserRole.ADMIN
    val context = LocalContext.current
    var pendingLabels by remember { mutableStateOf<ByteArray?>(null) }
    val labelsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        val pdf = pendingLabels
        pendingLabels = null
        if (uri != null && pdf != null) {
            val saved = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { it.write(pdf) }
                    ?: error("No se pudo abrir el archivo.")
            }.isSuccess
            Toast.makeText(
                context,
                if (saved) "Etiquetas guardadas en PDF." else "No se pudo guardar el PDF.",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    TopLevelScaffold(
        user = user,
        currentRoute = MsRoutes.INVENTORY,
        onNavigate = onNavigate,
        onLogout = onLogout,
        title = "Inventario"
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = MsSpacing.lg)
        ) {
            // Buscador
            OutlinedTextField(
                value = state.filter.query,
                onValueChange = viewModel::setQuery,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Buscar por código o descripción") },
                leadingIcon = { Icon(imageVector = Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                colors = msTextFieldColors(),
                shape = MaterialTheme.shapes.medium
            )

            Spacer(modifier = Modifier.height(MsSpacing.sm))

            // Filtros de estado
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(MsSpacing.sm)
            ) {
                StockFilter.entries.forEach { filter ->
                    MsChoiceChip(
                        text = filter.label,
                        selected = state.filter.status == filter,
                        onClick = { viewModel.setStatusFilter(filter) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(MsSpacing.xs))

            // Filtros de origen
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(MsSpacing.sm)
            ) {
                MsChoiceChip(
                    text = "Todos los orígenes",
                    selected = state.filter.origin == null,
                    onClick = { viewModel.setOriginFilter(null) }
                )
                Origin.entries.forEach { origin ->
                    MsChoiceChip(
                        text = origin.label,
                        selected = state.filter.origin == origin,
                        onClick = { viewModel.setOriginFilter(origin) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(MsSpacing.xs))

            // Orden del listado
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(MsSpacing.sm)
            ) {
                Text(
                    text = "Ordenar:",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.align(Alignment.CenterVertically)
                )
                StockSort.entries.forEach { sort ->
                    MsChoiceChip(
                        text = sort.label,
                        selected = state.filter.sort == sort,
                        onClick = { viewModel.setSort(sort) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(MsSpacing.sm))

            Text(
                text = "${state.filtered.size} de ${state.total} prendas · ${state.available} disponibles · ${state.sold} vendidas",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (isAdmin) {
                Spacer(modifier = Modifier.height(MsSpacing.sm))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(MsSpacing.sm)
                ) {
                    MsSecondaryButton(
                        text = "Escanear entrada",
                        onClick = onScanEntry,
                        icon = Icons.Rounded.QrCodeScanner,
                        modifier = Modifier.weight(1f)
                    )
                    MsSecondaryButton(
                        text = "Importar Excel",
                        onClick = onImportExcel,
                        icon = Icons.Rounded.UploadFile,
                        modifier = Modifier.weight(1f)
                    )
                }
                Spacer(modifier = Modifier.height(MsSpacing.sm))
                val availableToLabel = state.filtered.count { it.status == ProductStatus.AVAILABLE }
                MsSecondaryButton(
                    text = "Imprimir etiquetas PDF ($availableToLabel disponibles)",
                    onClick = {
                        val available = state.filtered.filter { it.status == ProductStatus.AVAILABLE }
                        if (available.isNotEmpty()) {
                            pendingLabels = LabelPdf.build(available)
                            labelsLauncher.launch("etiquetas_ms_${formatDate(System.currentTimeMillis()).replace("/", "-")}.pdf")
                        }
                    },
                    icon = Icons.Rounded.Print,
                    enabled = availableToLabel > 0 && !state.loading,
                    modifier = Modifier.fillMaxWidth()
                )
            } else {
                Spacer(modifier = Modifier.height(MsSpacing.sm))
                MsSecondaryButton(
                    text = "Registrar entrada escaneando",
                    onClick = onScanEntry,
                    icon = Icons.Rounded.QrCodeScanner,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            val feedback = state.feedback
            if (feedback != null) {
                Spacer(modifier = Modifier.height(MsSpacing.sm))
                FeedbackBanner(feedback = feedback)
            }

            if (state.priceHistory.isNotEmpty()) {
                Spacer(modifier = Modifier.height(MsSpacing.xs))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = { showHistory = !showHistory }) {
                        Text(
                            text = if (showHistory) "Ocultar historial de precios" else "Ver historial de precios (${state.priceHistory.size})",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                }
                if (showHistory) {
                    MsCard(modifier = Modifier.fillMaxWidth()) {
                        SectionLabel(text = "Historial de precios y costos")
                        Spacer(modifier = Modifier.height(MsSpacing.xs))
                        state.priceHistory.take(25).forEach { change ->
                            Column(modifier = Modifier.fillMaxWidth().padding(vertical = MsSpacing.xs)) {
                                Text(
                                    text = "${change.code} · ${change.description}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${change.source.label}: ${Money.format(change.oldPriceCents)} → ${Money.format(change.newPriceCents)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (change.newPriceCents >= change.oldPriceCents) MsSuccess else MaterialTheme.colorScheme.error
                                )
                                Text(
                                    text = "${change.changedByName} · ${formatDateTime(change.changedAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (state.priceHistory.size > 25) {
                            Text(
                                text = "Mostrando los 25 cambios más recientes de ${state.priceHistory.size}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(MsSpacing.md))

            when {
                state.loading -> {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(MsSpacing.xxxl),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }

                state.products.isEmpty() -> {
                    EmptyState(
                        icon = Icons.Rounded.Inventory2,
                        title = "Todavía no hay prendas registradas",
                        subtitle = if (isAdmin) {
                            "Registra la primera prenda escaneando su etiqueta o importa tu Excel/CSV."
                        } else {
                            "Pídele al administrador que cargue el inventario o registra una prenda escaneando su etiqueta."
                        }
                    )
                }

                state.filtered.isEmpty() -> {
                    EmptyState(
                        icon = Icons.Rounded.Search,
                        title = "Sin resultados",
                        subtitle = "No hay prendas que coincidan con la búsqueda o los filtros seleccionados."
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center
                    ) {
                        MsSecondaryButton(text = "Quitar filtros", onClick = viewModel::clearFilters)
                    }
                }

                else -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(MsSpacing.sm),
                        contentPadding = PaddingValues(bottom = MsSpacing.xxl)
                    ) {
                        items(items = state.filtered, key = { it.id }) { product ->
                            InventoryProductCard(
                                product = product,
                                canManage = isAdmin && product.status == ProductStatus.AVAILABLE,
                                onEdit = { editingProduct = product },
                                onDelete = { deletingProduct = product }
                            )
                        }
                    }
                }
            }
        }
    }

    val productToEdit = editingProduct
    if (productToEdit != null) {
        ProductEditDialog(
            product = productToEdit,
            onDismiss = { editingProduct = null },
            onSave = { description, priceCents, origin, costCents ->
                viewModel.updateProduct(productToEdit, description, priceCents, origin, costCents)
                editingProduct = null
            }
        )
    }

    val productToDelete = deletingProduct
    if (productToDelete != null) {
        MsConfirmDialog(
            title = "Eliminar prenda",
            text = "¿Eliminar la prenda ${productToDelete.code} — ${productToDelete.description}? " +
                "Solo se puede eliminar una prenda que aún no se ha vendido.",
            confirmText = "Eliminar",
            destructive = true,
            onConfirm = {
                viewModel.deleteProduct(productToDelete)
                deletingProduct = null
            },
            onDismiss = { deletingProduct = null }
        )
    }
}

@Composable
private fun InventoryProductCard(
    product: Product,
    canManage: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    MsCard(contentPadding = PaddingValues(MsSpacing.md)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = product.description,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(MsSpacing.xxs))
                Text(
                    text = "Código: ${product.code}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(MsSpacing.sm))
            Column(horizontalAlignment = Alignment.End) {
                ProductStatusBadge(status = product.status)
                Spacer(modifier = Modifier.height(MsSpacing.xs))
                OriginBadge(origin = product.origin)
            }
        }

        Spacer(modifier = Modifier.height(MsSpacing.sm))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Precio base",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = Money.format(product.basePriceCents),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (product.status == ProductStatus.SOLD) "Vendida" else "Ingresó",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = formatDate(product.soldAt ?: product.entryAt),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (product.costCents > 0L) {
            Spacer(modifier = Modifier.height(MsSpacing.xs))
            Text(
                text = "Costo ${Money.format(product.costCents)} · Ganancia estimada ${Money.format(product.basePriceCents - product.costCents)}",
                style = MaterialTheme.typography.bodySmall,
                color = if (product.basePriceCents - product.costCents >= 0) MsSuccess else MaterialTheme.colorScheme.error
            )
        }

        if (canManage) {
            Spacer(modifier = Modifier.height(MsSpacing.sm))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                TextButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(MsSpacing.xs))
                    Text("Editar", style = MaterialTheme.typography.labelLarge)
                }
                Spacer(modifier = Modifier.width(MsSpacing.xs))
                TextButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.Delete,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(MsSpacing.xs))
                    Text(
                        text = "Eliminar",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun ProductEditDialog(
    product: Product,
    onDismiss: () -> Unit,
    onSave: (description: String, basePriceCents: Long, origin: Origin, costCents: Long) -> Unit
) {
    var description by remember(product.id) { mutableStateOf(product.description) }
    var priceText by remember(product.id) { mutableStateOf(Money.formatPlain(product.basePriceCents)) }
    var costText by remember(product.id) {
        mutableStateOf(if (product.costCents > 0L) Money.formatPlain(product.costCents) else "")
    }
    var origin by remember(product.id) { mutableStateOf(product.origin) }
    var error by remember(product.id) { mutableStateOf<String?>(null) }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
        title = {
            Column {
                Text("Editar prenda", style = MaterialTheme.typography.titleLarge)
                Text(
                    text = "Código ${product.code}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MsSpacing.sm)) {
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it; error = null },
                    label = { Text("Descripción") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = msTextFieldColors(),
                    singleLine = false,
                    maxLines = 3
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it; error = null },
                    label = { Text("Precio base (USD)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = msTextFieldColors(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                OutlinedTextField(
                    value = costText,
                    onValueChange = { costText = it; error = null },
                    label = { Text("Costo de compra (USD, opcional)") },
                    placeholder = { Text("Vacío = sin costo registrado") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = msTextFieldColors(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                Text(
                    text = "Origen",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(MsSpacing.sm)) {
                    Origin.entries.forEach { option ->
                        MsChoiceChip(
                            text = option.label,
                            selected = origin == option,
                            onClick = { origin = option }
                        )
                    }
                }
                if (error != null) {
                    Text(
                        text = error.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val cents = com.mssaldos.liquidaciones.domain.model.Money.parseToCents(priceText)
                    val costCents = if (costText.isBlank()) 0L else com.mssaldos.liquidaciones.domain.model.Money.parseToCents(costText)
                    when {
                        description.isBlank() -> error = "La descripción es obligatoria."
                        cents == null -> error = "Escribe un precio válido, por ejemplo 35.00"
                        cents <= 0 -> error = "El precio base debe ser mayor a 0."
                        costCents == null -> error = "Escribe un costo válido o déjalo vacío."
                        costCents < 0 -> error = "El costo no puede ser negativo."
                        else -> onSave(description.trim(), cents, origin, costCents)
                    }
                }
            ) {
                Text(
                    text = "Guardar",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Cancelar",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    )
}
