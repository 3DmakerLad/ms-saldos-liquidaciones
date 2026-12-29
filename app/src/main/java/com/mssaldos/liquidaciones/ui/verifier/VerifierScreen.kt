package com.mssaldos.liquidaciones.ui.verifier

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mssaldos.liquidaciones.domain.model.Money
import com.mssaldos.liquidaciones.domain.model.User
import com.mssaldos.liquidaciones.domain.model.VerifyResult
import com.mssaldos.liquidaciones.ui.components.CodeInputField
import com.mssaldos.liquidaciones.ui.components.MsCard
import com.mssaldos.liquidaciones.ui.components.OriginBadge
import com.mssaldos.liquidaciones.ui.components.ScannerPanel
import com.mssaldos.liquidaciones.ui.components.SectionLabel
import com.mssaldos.liquidaciones.ui.navigation.MsRoutes
import com.mssaldos.liquidaciones.ui.navigation.TopLevelScaffold
import com.mssaldos.liquidaciones.ui.theme.MsError
import com.mssaldos.liquidaciones.ui.theme.MsGoldLight
import com.mssaldos.liquidaciones.ui.theme.MsSpacing
import com.mssaldos.liquidaciones.ui.theme.MsSuccess
import com.mssaldos.liquidaciones.ui.util.formatDateTime

/**
 * Verificador: escanea o escribe un código y muestra si no está registrado, está disponible
 * (con datos y precio) o ya fue vendido (con datos de la venta).
 */
@Composable
fun VerifierScreen(
    user: User,
    onNavigate: (String) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: VerifierViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    TopLevelScaffold(
        user = user,
        currentRoute = MsRoutes.VERIFIER,
        onNavigate = onNavigate,
        onLogout = onLogout,
        title = "Verificador"
    ) { innerPadding ->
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
                text = "Escanea la etiqueta o escribe el código para consultar si está registrado, disponible o vendido.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            ScannerPanel(
                onBarcode = viewModel::onCodeDetected,
                enabled = !state.checking,
                helperText = if (state.checking) "Consultando…" else "Apunta al código de barras",
                modifier = Modifier
                    .fillMaxWidth()
                    .height(230.dp)
            )

            CodeInputField(
                value = state.code,
                onValueChange = viewModel::onCodeChange,
                onSubmit = { code -> viewModel.verify(code) },
                label = "Código a verificar",
                placeholder = "Escanea, escribe o usa lector Bluetooth",
                buttonText = "Verificar",
                enabled = !state.checking,
                autoFocus = false
            )

            when {
                state.checking -> {
                    MsCard(modifier = Modifier.fillMaxWidth()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(24.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(MsSpacing.sm))
                            Text(
                                text = "Consultando el inventario…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                state.result != null -> VerifyResultCard(result = state.result ?: return@Column)

                else -> {
                    MsCard(modifier = Modifier.fillMaxWidth()) {
                        SectionLabel(text = "Resultados posibles")
                        Spacer(modifier = Modifier.height(MsSpacing.sm))
                        ResultHintRow(
                            icon = Icons.Rounded.SearchOff,
                            color = MsError,
                            title = "No registrado",
                            description = "El código no existe en el inventario."
                        )
                        ResultHintRow(
                            icon = Icons.Rounded.CheckCircle,
                            color = MsSuccess,
                            title = "Disponible",
                            description = "Muestra la descripción, el precio base y el origen de la prenda."
                        )
                        ResultHintRow(
                            icon = Icons.Rounded.Block,
                            color = MsError,
                            title = "Ya vendido",
                            description = "Muestra el precio de venta, el vendedor y la fecha de la venta."
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ResultHintRow(icon: ImageVector, color: Color, title: String, description: String) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = MsSpacing.xs),
        verticalAlignment = Alignment.Top
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
        Spacer(modifier = Modifier.width(MsSpacing.sm))
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun VerifyResultCard(result: VerifyResult) {
    when (result) {
        is VerifyResult.NotFound -> {
            val empty = result.code.isBlank()
            ResultCardFrame(
                borderColor = if (empty) MaterialTheme.colorScheme.outlineVariant else MsError.copy(alpha = 0.55f)
            ) {
                ResultHeader(
                    icon = Icons.Rounded.SearchOff,
                    tint = MsError,
                    badge = if (empty) "Sin código" else "No registrado",
                    badgeContainer = MaterialTheme.colorScheme.surfaceVariant,
                    badgeContent = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(MsSpacing.md))
                Text(
                    text = if (empty) "Escribe o escanea un código" else "Este código no está registrado",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(MsSpacing.xs))
                if (!empty) {
                    Text(
                        text = result.code,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(MsSpacing.xs))
                }
                Text(
                    text = if (empty) {
                        "Puedes escanear con la cámara, usar un lector Bluetooth o escribir el código."
                    } else {
                        "No existe una prenda con este código en el inventario. Revisa que la etiqueta " +
                            "esté registrada o que el código se haya leído completo."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        is VerifyResult.Available -> {
            val product = result.product
            ResultCardFrame(borderColor = MsSuccess.copy(alpha = 0.55f)) {
                ResultHeader(
                    icon = Icons.Rounded.CheckCircle,
                    tint = MsSuccess,
                    badge = "Disponible",
                    badgeContainer = Color(0xFF143024),
                    badgeContent = MsSuccess
                )
                Spacer(modifier = Modifier.height(MsSpacing.md))
                Text(
                    text = product.description,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(MsSpacing.xs))
                Text(
                    text = "Código: ${product.code}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(MsSpacing.md))
                PriceBlock(label = "Precio base", value = Money.format(product.basePriceCents), color = MsGoldLight)

                Spacer(modifier = Modifier.height(MsSpacing.md))
                DetailRow(label = "Origen") { OriginBadge(origin = product.origin) }
                DetailRow(label = "Ingresó") {
                    Text(
                        text = formatDateTime(product.entryAt),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(MsSpacing.sm))
                Text(
                    text = "Esta prenda está en stock y se puede vender.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MsSuccess
                )
            }
        }

        is VerifyResult.Sold -> {
            val product = result.product
            ResultCardFrame(borderColor = MsError.copy(alpha = 0.55f)) {
                ResultHeader(
                    icon = Icons.Rounded.Block,
                    tint = MsError,
                    badge = "Ya vendida",
                    badgeContainer = Color(0xFF3A1A16),
                    badgeContent = Color(0xFFFFA396)
                )
                Spacer(modifier = Modifier.height(MsSpacing.md))
                Text(
                    text = product.description,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(MsSpacing.xs))
                Text(
                    text = "Código: ${product.code}",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(MsSpacing.md))
                PriceBlock(
                    label = "Precio de venta",
                    value = result.salePriceCents?.let { Money.format(it) } ?: "No disponible",
                    color = Color(0xFFFFA396)
                )

                Spacer(modifier = Modifier.height(MsSpacing.md))
                DetailRow(label = "Precio base") {
                    Text(
                        text = Money.format(product.basePriceCents),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                DetailRow(label = "Origen") { OriginBadge(origin = product.origin) }
                DetailRow(label = "Vendedor") {
                    Text(
                        text = result.sellerName ?: "No disponible",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                DetailRow(label = "Fecha de venta") {
                    Text(
                        text = product.soldAt?.let { formatDateTime(it) } ?: "No disponible",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(modifier = Modifier.height(MsSpacing.sm))
                Text(
                    text = "Esta prenda ya salió del stock. No se puede volver a vender.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MsError
                )
            }
        }
    }
}

@Composable
private fun ResultCardFrame(
    borderColor: Color,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    MsCard(
        modifier = Modifier.fillMaxWidth(),
        borderColor = borderColor,
        content = content
    )
}

@Composable
private fun ResultHeader(
    icon: ImageVector,
    tint: Color,
    badge: String,
    badgeContainer: Color,
    badgeContent: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier.size(44.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(36.dp))
        }
        Spacer(modifier = Modifier.width(MsSpacing.sm))
        com.mssaldos.liquidaciones.ui.components.MsBadge(
            text = badge,
            containerColor = badgeContainer,
            contentColor = badgeContent
        )
    }
}

@Composable
private fun PriceBlock(label: String, value: String, color: Color) {
    Column {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.displaySmall,
            color = color,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DetailRow(label: String, content: @Composable () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(110.dp)
        )
        content()
    }
}
