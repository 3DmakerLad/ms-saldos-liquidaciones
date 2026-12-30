package com.mssaldos.liquidaciones.ui.sale

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.NoPhotography
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mssaldos.liquidaciones.domain.model.Money
import com.mssaldos.liquidaciones.domain.model.PaymentMethod
import com.mssaldos.liquidaciones.domain.model.Sale
import com.mssaldos.liquidaciones.domain.model.SaleDraftItem
import com.mssaldos.liquidaciones.domain.model.User
import com.mssaldos.liquidaciones.ui.components.CodeInputField
import com.mssaldos.liquidaciones.ui.components.EmptyState
import com.mssaldos.liquidaciones.ui.components.FeedbackBanner
import com.mssaldos.liquidaciones.ui.components.MsBadge
import com.mssaldos.liquidaciones.ui.components.MsCard
import com.mssaldos.liquidaciones.ui.components.MsChoiceChip
import com.mssaldos.liquidaciones.ui.components.MsPrimaryButton
import com.mssaldos.liquidaciones.ui.components.MsSecondaryButton
import com.mssaldos.liquidaciones.ui.components.OriginBadge
import com.mssaldos.liquidaciones.ui.components.ScannerPanel
import com.mssaldos.liquidaciones.ui.components.SectionLabel
import com.mssaldos.liquidaciones.ui.components.msTextFieldColors
import com.mssaldos.liquidaciones.ui.navigation.MsRoutes
import com.mssaldos.liquidaciones.ui.navigation.TopLevelScaffold
import com.mssaldos.liquidaciones.ui.theme.MsError
import com.mssaldos.liquidaciones.ui.theme.MsErrorContainer
import com.mssaldos.liquidaciones.ui.theme.MsGoldContainer
import com.mssaldos.liquidaciones.ui.theme.MsGoldLight
import com.mssaldos.liquidaciones.ui.theme.MsSpacing
import com.mssaldos.liquidaciones.ui.theme.MsSuccess
import com.mssaldos.liquidaciones.ui.theme.MsSuccessContainer

/**
 * Nueva venta (Vender): carrito por escaneo, ajuste de precio por prenda, pago en efectivo con
 * cálculo de vuelto y confirmación. Al confirmar, las prendas se descuentan del stock.
 */
@Composable
fun NewSaleScreen(
    user: User,
    onNavigate: (String) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: NewSaleViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var cameraEnabled by rememberSaveable { mutableStateOf(true) }
    var editingItem by remember { mutableStateOf<SaleDraftItem?>(null) }

    TopLevelScaffold(
        user = user,
        currentRoute = MsRoutes.NEW_SALE,
        onNavigate = onNavigate,
        onLogout = onLogout,
        title = "Nueva venta"
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding(),
            contentPadding = PaddingValues(
                start = MsSpacing.lg,
                end = MsSpacing.lg,
                bottom = MsSpacing.xxxl
            ),
            verticalArrangement = Arrangement.spacedBy(MsSpacing.md)
        ) {
            // ------------------------------------------------ Escaneo
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    SectionLabel(
                        text = "Escanear prendas",
                        modifier = Modifier.weight(1f)
                    )
                    MsChoiceChip(
                        text = if (cameraEnabled) "Cámara encendida" else "Cámara apagada",
                        selected = cameraEnabled,
                        onClick = {
                            if (!state.confirming) cameraEnabled = !cameraEnabled
                        }
                    )
                }
            }

            item {
                if (cameraEnabled) {
                    ScannerPanel(
                        onBarcode = { code -> viewModel.addCode(code) },
                        enabled = !state.checkingCode && !state.confirming,
                        helperText = when {
                            state.confirming -> "Procesando venta…"
                            state.checkingCode -> "Agregando prenda…"
                            else -> "Apunta al código de barras de cada prenda"
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp)
                    )
                } else {
                    MsCard(
                        modifier = Modifier.fillMaxWidth(),
                        containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.NoPhotography,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(MsSpacing.sm))
                            Text(
                                text = "Cámara apagada. Puedes encenderla para escanear o usar el lector Bluetooth / código manual.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(modifier = Modifier.height(MsSpacing.sm))
                        MsSecondaryButton(
                            text = "Encender cámara",
                            onClick = { cameraEnabled = true },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }

            item {
                CodeInputField(
                    value = state.codeInput,
                    onValueChange = viewModel::onCodeChange,
                    onSubmit = { code -> viewModel.addCode(code) },
                    label = "Código de la prenda",
                    placeholder = "Escanea, escribe o usa lector Bluetooth",
                    buttonText = "Agregar",
                    enabled = !state.checkingCode && !state.confirming,
                    autoFocus = false
                )
            }

            val addingFeedback = state.addingFeedback
            if (addingFeedback != null) {
                item {
                    FeedbackBanner(feedback = addingFeedback)
                }
            }

            // ------------------------------------------------ Carrito
            item {
                SectionLabel(
                    text = "Carrito (${state.items.size} ${if (state.items.size == 1) "prenda" else "prendas"})",
                    modifier = Modifier.padding(top = MsSpacing.xs),
                    trailing = {
                        if (state.items.isNotEmpty()) {
                            TextButton(
                                onClick = viewModel::clearCart,
                                enabled = !state.confirming
                            ) {
                                Text(
                                    text = "Vaciar",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MsError
                                )
                            }
                        }
                    }
                )
            }

            if (state.items.isEmpty()) {
                item {
                    MsCard(modifier = Modifier.fillMaxWidth()) {
                        EmptyState(
                            icon = Icons.Rounded.ShoppingCart,
                            title = "La venta está vacía",
                            subtitle = "Escanea la etiqueta de cada prenda con la cámara, el lector Bluetooth o escribe su código. " +
                                "Puedes ajustar el precio final de cada prenda antes de cobrar.",
                            modifier = Modifier.padding(vertical = 8.dp)
                        )
                    }
                }
            } else {
                items(items = state.items, key = { it.productId }) { item ->
                    CartItemCard(
                        item = item,
                        enabled = !state.confirming,
                        onEditPrice = { editingItem = item },
                        onRemove = { viewModel.removeItem(item.productId) }
                    )
                }
            }

            // ------------------------------------------------ Pago
            item {
                MsCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
                ) {
                    SectionLabel(text = "Forma de pago")
                    Spacer(modifier = Modifier.height(MsSpacing.sm))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(MsSpacing.sm)
                    ) {
                        PaymentMethod.entries.forEach { method ->
                            MsChoiceChip(
                                text = if (method == PaymentMethod.CASH) "Efectivo" else "Transferencia",
                                selected = state.paymentMethod == method,
                                onClick = { viewModel.onPaymentMethodChange(method) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(MsSpacing.md))

                    Row(verticalAlignment = Alignment.Bottom) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "TOTAL A PAGAR",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = Money.format(state.totalCents),
                                style = MaterialTheme.typography.displaySmall,
                                color = MsGoldLight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Text(
                            text = "${state.items.size} ${if (state.items.size == 1) "prenda" else "prendas"}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 6.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(MsSpacing.sm))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(MsSpacing.md))

                    if (!state.isCash) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(MsGoldContainer, RoundedCornerShape(14.dp))
                                .padding(horizontal = MsSpacing.md, vertical = MsSpacing.sm),
                            verticalAlignment = Alignment.Top
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountBalance,
                                contentDescription = null,
                                tint = MsGoldLight,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(MsSpacing.sm))
                            Text(
                                text = "Cobro por transferencia: no se pide efectivo ni se calcula vuelto. " +
                                    "Confirma solo cuando verifiques que el dinero llegó a la cuenta. " +
                                    "Esta venta no suma al efectivo esperado en caja.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MsGoldLight
                            )
                        }
                    } else {
                        OutlinedTextField(
                            value = state.cashText,
                        onValueChange = viewModel::onCashChange,
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("Efectivo recibido (USD)") },
                        placeholder = {
                            Text(if (state.totalCents > 0) "Ej.: ${Money.formatPlain(state.totalCents)}" else "0.00")
                        },
                        leadingIcon = { Icon(imageVector = Icons.Rounded.Payments, contentDescription = null) },
                        trailingIcon = {
                            if (state.cashText.isNotEmpty()) {
                                IconButton(
                                    onClick = viewModel::clearCash,
                                    enabled = !state.confirming
                                ) {
                                    Icon(imageVector = Icons.Rounded.Close, contentDescription = "Borrar efectivo")
                                }
                            }
                        },
                        singleLine = true,
                        enabled = !state.confirming,
                        colors = msTextFieldColors(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = MaterialTheme.shapes.medium
                    )

                    Spacer(modifier = Modifier.height(MsSpacing.sm))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(MsSpacing.sm)
                    ) {
                        val total = state.totalCents
                        val received = state.cashReceivedCents
                        MsChoiceChip(
                            text = "Exacto",
                            selected = total > 0 && state.cashText.isNotBlank() && received == total,
                            onClick = viewModel::setExactCash
                        )
                        listOf(2000L, 5000L, 10000L).forEach { bill ->
                            MsChoiceChip(
                                text = Money.format(bill).removeSuffix(".00"),
                                selected = state.cashText.isNotBlank() && received == bill && bill != total,
                                onClick = { viewModel.setCashAmount(bill) }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(MsSpacing.md))

                    when {
                        state.items.isEmpty() -> {
                            Text(
                                text = "Cuando agregues prendas podrás calcular el vuelto.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        state.cashText.isBlank() -> {
                            Text(
                                text = "Escribe el efectivo que entrega el cliente. El vuelto se calcula automáticamente.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        state.cashEnough -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MsSuccessContainer, RoundedCornerShape(14.dp))
                                    .padding(horizontal = MsSpacing.md, vertical = MsSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "VUELTO",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MsSuccess,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = Money.format(state.changeCents),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MsSuccess
                                )
                            }
                        }

                        else -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(MsErrorContainer, RoundedCornerShape(14.dp))
                                    .padding(horizontal = MsSpacing.md, vertical = MsSpacing.sm),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "FALTA POR CUBRIR",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MsError,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = Money.format(state.missingCents),
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MsError
                                )
                            }
                        }
                    }
                    }

                    Spacer(modifier = Modifier.height(MsSpacing.sm))
                    Text(
                        text = if (state.isCash) {
                            "Fondo de caja para dar suelto: ${Money.format(state.cashFundCents)}. " +
                                "Si confirmas esta venta, el efectivo esperado en caja será " +
                                "${Money.format(state.expectedCashAfterSaleCents)} (fondo + venta)."
                        } else {
                            "Fondo de caja: ${Money.format(state.cashFundCents)}. El efectivo esperado en caja " +
                                "sigue siendo ${Money.format(state.expectedCashAfterSaleCents)} porque la transferencia " +
                                "no entra al efectivo de caja."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (state.saleError != null) {
                        Spacer(modifier = Modifier.height(MsSpacing.sm))
                        FeedbackBanner(
                            feedback = com.mssaldos.liquidaciones.domain.model.UiFeedback(
                                message = state.saleError.orEmpty(),
                                kind = com.mssaldos.liquidaciones.domain.model.FeedbackKind.ERROR
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(MsSpacing.md))

                    MsPrimaryButton(
                        text = if (state.items.isEmpty()) {
                            "Confirmar venta"
                        } else {
                            "Confirmar venta · ${Money.format(state.totalCents)}"
                        },
                        onClick = viewModel::confirmSale,
                        modifier = Modifier.fillMaxWidth(),
                        enabled = state.items.isNotEmpty() && !state.confirming,
                        loading = state.confirming
                    )
                }
            }
        }
    }

    val itemToEdit = editingItem
    if (itemToEdit != null) {
        PriceEditDialog(
            item = itemToEdit,
            actor = user,
            onDismiss = { editingItem = null },
            onSave = { newPriceCents ->
                viewModel.changeItemPrice(itemToEdit.productId, newPriceCents)
                editingItem = null
            }
        )
    }

    val completedSale = state.completedSale
    if (completedSale != null) {
        SaleCompletedDialog(
            sale = completedSale,
            onDismiss = viewModel::dismissCompletedSale
        )
    }
}

@Composable
private fun CartItemCard(
    item: SaleDraftItem,
    enabled: Boolean,
    onEditPrice: () -> Unit,
    onRemove: () -> Unit
) {
    MsCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(MsSpacing.md)
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.description,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(MsSpacing.xxs))
                Text(
                    text = "Código: ${item.code}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(MsSpacing.xs))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OriginBadge(origin = item.origin)
                    if (item.priceChanged) {
                        Spacer(modifier = Modifier.width(MsSpacing.xs))
                        MsBadge(
                            text = "Precio ajustado",
                            containerColor = MsGoldContainer,
                            contentColor = MsGoldLight
                        )
                    }
                }
            }
            IconButton(onClick = onRemove, enabled = enabled) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Quitar prenda",
                    tint = MsError
                )
            }
        }

        Spacer(modifier = Modifier.height(MsSpacing.sm))

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (item.priceChanged) {
                        "Precio base ${Money.format(item.basePriceCents)}"
                    } else {
                        "Precio base"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textDecoration = if (item.priceChanged) TextDecoration.LineThrough else null
                )
                Text(
                    text = Money.format(item.salePriceCents),
                    style = MaterialTheme.typography.titleLarge,
                    color = if (item.priceChanged) MsGoldLight else MaterialTheme.colorScheme.onSurface
                )
            }
            TextButton(onClick = onEditPrice, enabled = enabled) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(MsSpacing.xs))
                Text("Cambiar precio", style = MaterialTheme.typography.labelLarge)
            }
        }

        if (item.priceChanged) {
            Spacer(modifier = Modifier.height(MsSpacing.xxs))
            Text(
                text = "Precio final ajustado por ${item.priceChangedByName ?: "usuario"} " +
                    "(base ${Money.format(item.basePriceCents)} → final ${Money.format(item.salePriceCents)}).",
                style = MaterialTheme.typography.bodySmall,
                color = MsGoldLight
            )
        }
    }
}

@Composable
private fun PriceEditDialog(
    item: SaleDraftItem,
    actor: User,
    onDismiss: () -> Unit,
    onSave: (Long) -> Unit
) {
    var priceText by remember(item.productId, item.salePriceCents) {
        mutableStateOf(Money.formatPlain(item.salePriceCents))
    }
    var error by remember(item.productId) { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
        title = {
            Column {
                Text("Cambiar precio de venta", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(MsSpacing.xxs))
                Text(
                    text = "${item.description} · ${item.code}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MsSpacing.sm)) {
                Text(
                    text = "Precio base: ${Money.format(item.basePriceCents)}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it; error = null },
                    label = { Text("Precio final (USD)") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = msTextFieldColors(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                Text(
                    text = "El precio final puede ser mayor o menor que el base. Quedará registrado que " +
                        "${actor.displayName} (${actor.role.label}) hizo el ajuste.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (item.priceChanged) {
                    Text(
                        text = "Ajuste actual: ${Money.format(item.salePriceCents)} por ${item.priceChangedByName ?: "usuario"}. " +
                            "Si escribes el precio base (${Money.format(item.basePriceCents)}), la prenda vuelve a su precio normal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MsGoldLight
                    )
                }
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
                    val cents = Money.parseToCents(priceText)
                    when {
                        cents == null -> error = "Escribe un precio válido, por ejemplo 29.90"
                        else -> onSave(cents)
                    }
                }
            ) {
                Text(
                    text = "Guardar precio",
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

@Composable
private fun SaleCompletedDialog(
    sale: Sale,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Payments,
                    contentDescription = null,
                    tint = MsSuccess,
                    modifier = Modifier.size(28.dp)
                )
                Spacer(modifier = Modifier.width(MsSpacing.sm))
                Text("Venta registrada", style = MaterialTheme.typography.titleLarge)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MsSpacing.sm)) {
                Text(
                    text = "Se descontaron ${sale.itemsCount} ${if (sale.itemsCount == 1) "prenda" else "prendas"} del inventario. " +
                        "Ya no aparecen como disponibles.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SaleSummaryRow("Total cobrado", Money.format(sale.totalCents), MaterialTheme.colorScheme.onSurface)
                SaleSummaryRow("Forma de pago", sale.paymentMethod.label, MaterialTheme.colorScheme.onSurface)
                if (sale.isCash) {
                    SaleSummaryRow("Efectivo recibido", Money.format(sale.cashReceivedCents), MaterialTheme.colorScheme.onSurface)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MsGoldContainer, RoundedCornerShape(14.dp))
                            .padding(horizontal = MsSpacing.md, vertical = MsSpacing.sm),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "VUELTO ENTREGADO",
                            style = MaterialTheme.typography.labelMedium,
                            color = MsGoldLight,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = Money.format(sale.changeCents),
                            style = MaterialTheme.typography.headlineSmall,
                            color = MsGoldLight
                        )
                    }
                } else {
                    Text(
                        text = "Cobro por transferencia verificado. Esta venta no suma al efectivo esperado en caja.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MsGoldLight
                    )
                }
                Text(
                    text = "Vendedor: ${sale.sellerName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(
                    text = "Nueva venta",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    )
}

@Composable
private fun SaleSummaryRow(label: String, value: String, valueColor: Color) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = valueColor
        )
    }
}
