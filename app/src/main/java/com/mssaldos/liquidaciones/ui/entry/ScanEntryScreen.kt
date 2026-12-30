package com.mssaldos.liquidaciones.ui.entry

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mssaldos.liquidaciones.domain.model.Money
import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.ui.components.CodeInputField
import com.mssaldos.liquidaciones.ui.components.FeedbackBanner
import com.mssaldos.liquidaciones.ui.components.MsCard
import com.mssaldos.liquidaciones.ui.components.MsChoiceChip
import com.mssaldos.liquidaciones.ui.components.MsPrimaryButton
import com.mssaldos.liquidaciones.ui.components.ScannerPanel
import com.mssaldos.liquidaciones.ui.components.SectionLabel
import com.mssaldos.liquidaciones.ui.components.msTextFieldColors
import com.mssaldos.liquidaciones.ui.navigation.SecondaryScaffold
import com.mssaldos.liquidaciones.ui.theme.MsError
import com.mssaldos.liquidaciones.ui.theme.MsSpacing

/**
 * Escanear entrada: registra una prenda individual con su código de barras.
 * Tres formas de lectura: cámara (CameraX + ML Kit), lector Bluetooth HID o teclado manual.
 */
@Composable
fun ScanEntryScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ScanEntryViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    SecondaryScaffold(title = "Escanear entrada", onBack = onBack) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MsSpacing.lg)
                .padding(bottom = MsSpacing.xxl),
            verticalArrangement = Arrangement.spacedBy(MsSpacing.md)
        ) {
            Text(
                text = "Apunta la cámara al código de la etiqueta. También puedes usar un lector Bluetooth " +
                    "(toca el campo Código y escanea) o escribir el código a mano.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            ScannerPanel(
                onBarcode = viewModel::onCodeDetected,
                enabled = !state.saving,
                helperText = if (state.checkingCode) "Verificando código…" else "Apunta al código de barras",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
            )

            val feedback = state.feedback
            if (feedback != null) {
                FeedbackBanner(feedback = feedback)
            }

            MsCard {
                SectionLabel(text = "Datos de la prenda")
                Spacer(modifier = Modifier.height(MsSpacing.sm))

                CodeInputField(
                    value = state.code,
                    onValueChange = viewModel::onCodeChange,
                    onSubmit = viewModel::onSubmitCode,
                    label = "Código de barras",
                    placeholder = "Escanea, escribe o usa lector Bluetooth",
                    buttonText = "Verificar",
                    enabled = !state.saving,
                    autoFocus = false
                )

                if (state.duplicateWarning != null) {
                    Spacer(modifier = Modifier.height(MsSpacing.sm))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Warning,
                            contentDescription = null,
                            tint = MsError,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                        Spacer(modifier = Modifier.width(MsSpacing.xs))
                        Text(
                            text = state.duplicateWarning.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MsError
                        )
                    }
                }

                Spacer(modifier = Modifier.height(MsSpacing.md))

                OutlinedTextField(
                    value = state.description,
                    onValueChange = viewModel::onDescriptionChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Descripción") },
                    placeholder = { Text("Ej.: Casaca jean azul talla M") },
                    enabled = !state.saving,
                    colors = msTextFieldColors(),
                    singleLine = false,
                    maxLines = 3
                )

                Spacer(modifier = Modifier.height(MsSpacing.md))

                OutlinedTextField(
                    value = state.priceText,
                    onValueChange = viewModel::onPriceChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Precio base (USD)") },
                    placeholder = { Text("35.00") },
                    enabled = !state.saving,
                    colors = msTextFieldColors(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )

                Spacer(modifier = Modifier.height(MsSpacing.md))

                OutlinedTextField(
                    value = state.costText,
                    onValueChange = viewModel::onCostChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Costo de compra (USD, opcional)") },
                    placeholder = { Text("Ej.: 18.00 · Vacío = sin costo") },
                    supportingText = { Text("Sirve para calcular la ganancia al vender.") },
                    enabled = !state.saving,
                    colors = msTextFieldColors(),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )

                Spacer(modifier = Modifier.height(MsSpacing.md))

                Text(
                    text = "ORIGEN",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(MsSpacing.xs))
                Row(horizontalArrangement = Arrangement.spacedBy(MsSpacing.sm)) {
                    Origin.entries.forEach { origin ->
                        MsChoiceChip(
                            text = origin.label,
                            selected = state.origin == origin,
                            onClick = { viewModel.onOriginChange(origin) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(MsSpacing.lg))

                MsPrimaryButton(
                    text = "Registrar prenda",
                    onClick = viewModel::register,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !state.saving,
                    loading = state.saving
                )
            }

            if (state.recent.isNotEmpty()) {
                MsCard(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)) {
                    SectionLabel(text = "Registradas en esta sesión")
                    Spacer(modifier = Modifier.height(MsSpacing.sm))
                    state.recent.forEach { product ->
                        Column(modifier = Modifier.padding(vertical = MsSpacing.xs)) {
                            Text(
                                text = product.description,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${product.code} · ${Money.format(product.basePriceCents)} · ${product.origin.label}",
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
