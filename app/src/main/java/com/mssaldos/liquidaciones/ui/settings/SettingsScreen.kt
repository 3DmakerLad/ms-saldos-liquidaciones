package com.mssaldos.liquidaciones.ui.settings

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mssaldos.liquidaciones.BuildConfig
import com.mssaldos.liquidaciones.R
import com.mssaldos.liquidaciones.domain.model.BackupAction
import com.mssaldos.liquidaciones.domain.model.BackupRecord
import com.mssaldos.liquidaciones.domain.model.Money
import com.mssaldos.liquidaciones.domain.model.User
import com.mssaldos.liquidaciones.domain.model.UserRole
import com.mssaldos.liquidaciones.ui.components.FeedbackBanner
import com.mssaldos.liquidaciones.ui.components.MsBadge
import com.mssaldos.liquidaciones.ui.components.MsCard
import com.mssaldos.liquidaciones.ui.components.MsChoiceChip
import com.mssaldos.liquidaciones.ui.components.MsConfirmDialog
import com.mssaldos.liquidaciones.ui.components.MsPrimaryButton
import com.mssaldos.liquidaciones.ui.components.MsSecondaryButton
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
import com.mssaldos.liquidaciones.ui.util.formatBytes
import com.mssaldos.liquidaciones.ui.util.formatDateTime
import kotlinx.coroutines.delay
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Configuración (solo administrador): fondo de caja, usuarios, respaldo local (exportar/importar/
 * copia automática) e historial. La sesión se cierra al restaurar un respaldo.
 */
@Composable
fun SettingsScreen(
    user: User,
    onNavigate: (String) -> Unit,
    onLogout: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val scrollState = rememberScrollState()

    var pendingImportUri by remember { mutableStateOf<Uri?>(null) }
    var confirmAutoRestore by remember { mutableStateOf(false) }
    var showAddUser by remember { mutableStateOf(false) }
    var passwordUser by remember { mutableStateOf<User?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) viewModel.exportBackup(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        pendingImportUri = uri
    }

    // Llevar el aviso a la vista cada vez que aparece (los botones de respaldo están al final).
    LaunchedEffect(state.feedback) {
        if (state.feedback != null) {
            scrollState.animateScrollTo(0)
        }
    }
    // Cerrar automáticamente los avisos de éxito después de unos segundos.
    LaunchedEffect(state.feedback?.message, state.feedback?.kind) {
        val feedback = state.feedback
        if (feedback != null && feedback.kind != com.mssaldos.liquidaciones.domain.model.FeedbackKind.ERROR) {
            delay(8_000)
            if (state.feedback == feedback) viewModel.clearFeedback()
        }
    }

    TopLevelScaffold(
        user = user,
        currentRoute = MsRoutes.SETTINGS,
        onNavigate = onNavigate,
        onLogout = onLogout,
        title = "Configuración"
    ) { innerPadding ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(scrollState)
                .padding(horizontal = MsSpacing.lg)
                .padding(bottom = MsSpacing.xxxl),
            verticalArrangement = Arrangement.spacedBy(MsSpacing.md)
        ) {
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

            // ------------------------------------------------ Fondo de caja
            MsCard(modifier = Modifier.fillMaxWidth()) {
                SectionLabel(text = "Fondo de caja (suelto)")
                Spacer(modifier = Modifier.height(MsSpacing.xs))
                Text(
                    text = "Es el efectivo que siempre se deja en caja para dar vuelto. Se suma a las ventas " +
                        "en efectivo de hoy para calcular el efectivo esperado en caja (en Inicio y Reportes). " +
                        "No es un gasto: es tu base de suelto.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(MsSpacing.sm))
                OutlinedTextField(
                    value = state.cashFundText,
                    onValueChange = viewModel::onCashFundTextChange,
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Fondo de caja (USD)") },
                    placeholder = { Text("Ej.: 50.00") },
                    leadingIcon = { Icon(imageVector = Icons.Rounded.Payments, contentDescription = null) },
                    singleLine = true,
                    enabled = !state.savingCashFund,
                    colors = msTextFieldColors(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal)
                )
                Spacer(modifier = Modifier.height(MsSpacing.xs))
                Text(
                    text = "Fondo guardado actualmente: ${Money.format(state.cashFundCents)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(MsSpacing.sm))
                MsPrimaryButton(
                    text = "Guardar fondo de caja",
                    onClick = viewModel::saveCashFund,
                    modifier = Modifier.fillMaxWidth(),
                    loading = state.savingCashFund
                )
            }

            // ------------------------------------------------ Usuarios
            MsCard(modifier = Modifier.fillMaxWidth()) {
                SectionLabel(
                    text = "Usuarios",
                    trailing = {
                        TextButton(
                            onClick = { showAddUser = true },
                            enabled = !state.userActionInProgress
                        ) {
                            Icon(imageVector = Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(MsSpacing.xxs))
                            Text("Nuevo", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                )
                Spacer(modifier = Modifier.height(MsSpacing.xs))
                Text(
                    text = "Administrador: acceso total (inventario, ventas, precios, reportes, usuarios, respaldos y configuración).\n" +
                        "Empleado: registra entradas, vende (puede ajustar el precio final), verifica códigos y ve el stock. " +
                        "No ve reportes ni configuración, no gestiona respaldos/usuarios y no edita ni elimina prendas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(MsSpacing.sm))

                state.users.forEach { account ->
                    UserRow(
                        account = account,
                        isCurrentUser = account.id == user.id,
                        enabled = !state.userActionInProgress,
                        onChangePassword = { passwordUser = account },
                        onToggleActive = { viewModel.setUserActive(account, !account.isActive) }
                    )
                    Spacer(modifier = Modifier.height(MsSpacing.sm))
                }
            }

            // ------------------------------------------------ Respaldos
            MsCard(modifier = Modifier.fillMaxWidth()) {
                SectionLabel(text = "Respaldo local")
                Spacer(modifier = Modifier.height(MsSpacing.xs))
                Text(
                    text = "Respaldo en un archivo JSON legible (puedes abrirlo o copiarlo a una PC). Incluye " +
                        "usuarios (sin contraseñas en texto), prendas, ventas, detalle de ventas y fondo de caja. " +
                        "Funciona sin internet.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(MsSpacing.md))

                // Copia automática
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            if (state.autoBackupExists) MsSuccessContainer else MaterialTheme.colorScheme.surfaceVariant,
                            RoundedCornerShape(14.dp)
                        )
                        .padding(MsSpacing.md),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (state.autoBackupExists) Icons.Rounded.CheckCircle else Icons.Rounded.Backup,
                        contentDescription = null,
                        tint = if (state.autoBackupExists) MsSuccess else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.width(MsSpacing.sm))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Copia automática diaria (en este celular)",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (state.autoBackupExists) {
                                "Disponible" + (state.autoBackupModifiedMillis?.let { " · última: ${formatDateTime(it)}" } ?: "")
                            } else {
                                "Todavía no se ha creado. WorkManager la genera una vez al día; también puedes crearla ahora."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(MsSpacing.md))

                val busy = state.exporting || state.importing || state.autoBackupWorking
                MsPrimaryButton(
                    text = if (state.exporting) "Exportando…" else "Exportar respaldo (JSON)",
                    onClick = {
                        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd_HHmm"))
                        exportLauncher.launch("ms_saldos_respaldo_$stamp.json")
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    loading = state.exporting,
                    icon = Icons.Rounded.Download
                )
                Spacer(modifier = Modifier.height(MsSpacing.sm))
                MsSecondaryButton(
                    text = if (state.importing) "Restaurando…" else "Importar respaldo desde archivo",
                    onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    icon = Icons.Rounded.Upload
                )
                Spacer(modifier = Modifier.height(MsSpacing.sm))
                MsSecondaryButton(
                    text = if (state.autoBackupWorking) "Creando copia…" else "Crear copia automática ahora",
                    onClick = viewModel::createAutoBackupNow,
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy,
                    icon = Icons.Rounded.Backup
                )
                Spacer(modifier = Modifier.height(MsSpacing.sm))
                MsSecondaryButton(
                    text = "Restaurar última copia automática",
                    onClick = { confirmAutoRestore = true },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !busy && state.autoBackupExists,
                    icon = Icons.Rounded.Restore
                )

                Spacer(modifier = Modifier.height(MsSpacing.sm))
                Text(
                    text = "Importar o restaurar reemplaza todas las prendas, ventas y usuarios actuales por los del respaldo. " +
                        "Al terminar se cierra la sesión y debes ingresar con un usuario del respaldo restaurado. " +
                        "Si el archivo no es válido, no se cambia nada.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MsGoldLight
                )

                Spacer(modifier = Modifier.height(MsSpacing.md))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(MsSpacing.md))

                SectionLabel(text = "Historial de respaldos")
                Spacer(modifier = Modifier.height(MsSpacing.xs))
                if (state.backups.isEmpty()) {
                    Text(
                        text = "Aún no hay respaldos exportados ni importados.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    state.backups.take(10).forEach { record ->
                        BackupRecordRow(record = record)
                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    }
                    if (state.backups.size > 10) {
                        Text(
                            text = "Mostrando los 10 movimientos más recientes de ${state.backups.size}.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // ------------------------------------------------ Acerca de
            MsCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // TODO: reemplazar logo_ms.png placeholder por el logo real (mismo nombre de archivo).
                    Image(
                        painter = painterResource(id = R.drawable.logo_ms),
                        contentDescription = null,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(56.dp)
                    )
                    Spacer(modifier = Modifier.width(MsSpacing.md))
                    Column {
                        Text(
                            text = "MS Saldos y Liquidaciones",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Versión ${BuildConfig.VERSION_NAME} · Moneda: dólar (USD)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(MsSpacing.sm))
                Text(
                    text = "App 100% local para un solo celular: no necesita internet ni cuentas. " +
                        "Respaldo automático diario con WorkManager. Google Drive y sincronización entre varios " +
                        "equipos están planificados para una siguiente fase.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    // ------------------------------------------------ Diálogos

    val uriToImport = pendingImportUri
    if (uriToImport != null) {
        MsConfirmDialog(
            title = "Restaurar respaldo",
            text = "Se reemplazarán TODAS las prendas, ventas y usuarios actuales por los del archivo elegido. " +
                "Si el archivo es válido, al terminar se cerrará la sesión. Esta acción no se puede deshacer. ¿Continuar?",
            confirmText = "Restaurar",
            destructive = true,
            onConfirm = {
                pendingImportUri = null
                viewModel.importBackup(uriToImport)
            },
            onDismiss = { pendingImportUri = null }
        )
    }

    if (confirmAutoRestore) {
        MsConfirmDialog(
            title = "Restaurar copia automática",
            text = "Se reemplazarán TODAS las prendas, ventas y usuarios actuales por los de la última copia " +
                "automática guardada en este celular. Al terminar se cerrará la sesión. ¿Continuar?",
            confirmText = "Restaurar",
            destructive = true,
            onConfirm = {
                confirmAutoRestore = false
                viewModel.restoreAutoBackup()
            },
            onDismiss = { confirmAutoRestore = false }
        )
    }

    if (showAddUser) {
        AddUserDialog(
            onDismiss = { showAddUser = false },
            onSave = { username, displayName, role, password ->
                viewModel.createUser(username, displayName, role, password)
                showAddUser = false
            }
        )
    }

    val userForPassword = passwordUser
    if (userForPassword != null) {
        ChangePasswordDialog(
            user = userForPassword,
            onDismiss = { passwordUser = null },
            onSave = { newPassword ->
                viewModel.changePassword(userForPassword.id, newPassword)
                passwordUser = null
            }
        )
    }
}

@Composable
private fun UserRow(
    account: User,
    isCurrentUser: Boolean,
    enabled: Boolean,
    onChangePassword: () -> Unit,
    onToggleActive: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
            .padding(MsSpacing.md)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = account.displayName,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "@${account.username} · ${account.role.label}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(MsSpacing.sm))
            if (isCurrentUser) {
                MsBadge(text = "Tú", containerColor = MsGoldContainer, contentColor = MsGoldLight)
                Spacer(modifier = Modifier.width(MsSpacing.xs))
            }
            if (!account.isActive) {
                MsBadge(text = "Inactivo", containerColor = MsErrorContainer, contentColor = MsError)
            }
        }
        Spacer(modifier = Modifier.height(MsSpacing.xs))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onChangePassword, enabled = enabled) {
                Text(
                    text = "Cambiar contraseña",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            if (!isCurrentUser) {
                TextButton(onClick = onToggleActive, enabled = enabled) {
                    Text(
                        text = if (account.isActive) "Desactivar" else "Activar",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (account.isActive) MsError else MsSuccess
                    )
                }
            }
        }
    }
}

@Composable
private fun BackupRecordRow(record: BackupRecord) {
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = MsSpacing.sm)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            MsBadge(
                text = if (record.action == BackupAction.IMPORT) "Importado" else "Exportado",
                containerColor = if (record.action == BackupAction.IMPORT) MsGoldContainer else MsSuccessContainer,
                contentColor = if (record.action == BackupAction.IMPORT) MsGoldLight else MsSuccess
            )
            Spacer(modifier = Modifier.width(MsSpacing.sm))
            Text(
                text = record.fileName,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(MsSpacing.xxs))
        Text(
            text = "${formatDateTime(record.createdAt)} · ${formatBytes(record.sizeBytes)} · ${record.createdByName ?: "Sistema"}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun AddUserDialog(
    onDismiss: () -> Unit,
    onSave: (username: String, displayName: String, role: UserRole, password: String) -> Unit
) {
    var username by remember { mutableStateOf("") }
    var displayName by remember { mutableStateOf("") }
    var role by remember { mutableStateOf(UserRole.EMPLOYEE) }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val textColors = msTextFieldColors()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
        title = { Text("Nuevo usuario", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(MsSpacing.sm)
            ) {
                OutlinedTextField(
                    value = displayName,
                    onValueChange = { displayName = it; error = null },
                    label = { Text("Nombre visible") },
                    placeholder = { Text("Ej.: María López") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = textColors,
                    singleLine = true
                )
                OutlinedTextField(
                    value = username,
                    onValueChange = { username = it; error = null },
                    label = { Text("Usuario") },
                    placeholder = { Text("Ej.: maria") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = textColors,
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii)
                )
                Text(
                    text = "3 a 20 caracteres: minúsculas, números, punto, guion o guion bajo (sin espacios).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "ROL",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(MsSpacing.sm)) {
                    UserRole.entries.forEach { option ->
                        MsChoiceChip(
                            text = option.label,
                            selected = role == option,
                            onClick = { role = option; error = null }
                        )
                    }
                }
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; error = null },
                    label = { Text("Contraseña") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = textColors,
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it; error = null },
                    label = { Text("Repetir contraseña") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = textColors,
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                Text(
                    text = "Mínimo 6 caracteres. La contraseña se guarda cifrada (PBKDF2) en el celular.",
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
                    when {
                        displayName.isBlank() -> error = "Escribe el nombre visible."
                        username.isBlank() -> error = "Escribe el nombre de usuario."
                        password.length < 6 -> error = "La contraseña debe tener al menos 6 caracteres."
                        password != confirmPassword -> error = "Las contraseñas no coinciden."
                        else -> onSave(username.trim(), displayName.trim(), role, password)
                    }
                }
            ) {
                Text(
                    text = "Crear usuario",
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
private fun ChangePasswordDialog(
    user: User,
    onDismiss: () -> Unit,
    onSave: (newPassword: String) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val textColors = msTextFieldColors()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.extraLarge,
        title = {
            Column {
                Text("Cambiar contraseña", style = MaterialTheme.typography.titleLarge)
                Spacer(modifier = Modifier.height(MsSpacing.xxs))
                Text(
                    text = "${user.displayName} (@${user.username})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(MsSpacing.sm)) {
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it; error = null },
                    label = { Text("Nueva contraseña") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = textColors,
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = { confirmPassword = it; error = null },
                    label = { Text("Repetir nueva contraseña") },
                    modifier = Modifier.fillMaxWidth(),
                    colors = textColors,
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password)
                )
                Text(
                    text = "Mínimo 6 caracteres. La contraseña anterior deja de funcionar de inmediato.",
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
                    when {
                        password.length < 6 -> error = "La contraseña debe tener al menos 6 caracteres."
                        password != confirmPassword -> error = "Las contraseñas no coinciden."
                        else -> onSave(password)
                    }
                }
            ) {
                Text(
                    text = "Guardar contraseña",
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
