package com.mssaldos.liquidaciones.ui.settings

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mssaldos.liquidaciones.domain.model.BackupRecord
import com.mssaldos.liquidaciones.domain.model.FeedbackKind
import com.mssaldos.liquidaciones.domain.model.Money
import com.mssaldos.liquidaciones.domain.model.UiFeedback
import com.mssaldos.liquidaciones.domain.model.User
import com.mssaldos.liquidaciones.domain.model.UserRole
import com.mssaldos.liquidaciones.domain.repository.AuthRepository
import com.mssaldos.liquidaciones.domain.repository.BackupRepository
import com.mssaldos.liquidaciones.domain.repository.SettingsRepository
import com.mssaldos.liquidaciones.domain.session.SessionManager
import com.mssaldos.liquidaciones.domain.usecase.settings.UpdateCashFundUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class SettingsUiState(
    val loading: Boolean = true,
    val cashFundCents: Long = 0L,
    val cashFundText: String = "",
    val cashFundInitialized: Boolean = false,
    val savingCashFund: Boolean = false,
    val users: List<User> = emptyList(),
    val userActionInProgress: Boolean = false,
    val backups: List<BackupRecord> = emptyList(),
    val autoBackupExists: Boolean = false,
    val autoBackupModifiedMillis: Long? = null,
    val exporting: Boolean = false,
    val importing: Boolean = false,
    val autoBackupWorking: Boolean = false,
    val feedback: UiFeedback? = null
)

/**
 * Configuración del administrador: fondo de caja, usuarios (crear, contraseña, activar/desactivar),
 * respaldo local (exportar, importar, copia automática diaria) e historial de respaldos.
 *
 * Al importar o restaurar un respaldo se cierra la sesión con un aviso: hay que ingresar con un
 * usuario del respaldo restaurado.
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val authRepository: AuthRepository,
    private val backupRepository: BackupRepository,
    private val settingsRepository: SettingsRepository,
    private val updateCashFundUseCase: UpdateCashFundUseCase,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                _uiState.update { state ->
                    if (!state.cashFundInitialized) {
                        state.copy(
                            cashFundCents = settings.cashFundCents,
                            cashFundText = Money.formatPlain(settings.cashFundCents),
                            cashFundInitialized = true,
                            loading = false
                        )
                    } else {
                        state.copy(cashFundCents = settings.cashFundCents)
                    }
                }
            }
        }
        viewModelScope.launch {
            authRepository.observeUsers().collect { users ->
                _uiState.update { it.copy(users = users) }
            }
        }
        viewModelScope.launch {
            backupRepository.observeBackups().collect { backups ->
                _uiState.update { it.copy(backups = backups) }
            }
        }
        refreshAutoBackupInfo()
    }

    // ---------------------------------------------------------------- Avisos

    fun clearFeedback() {
        _uiState.update { it.copy(feedback = null) }
    }

    private fun postFeedback(message: String, kind: FeedbackKind) {
        _uiState.update { it.copy(feedback = UiFeedback(message, kind)) }
    }

    // ---------------------------------------------------------------- Fondo de caja

    fun onCashFundTextChange(value: String) {
        _uiState.update { it.copy(cashFundText = value) }
    }

    fun saveCashFund() {
        val state = _uiState.value
        if (state.savingCashFund) return
        val cents = Money.parseToCents(state.cashFundText)
        if (cents == null) {
            postFeedback(
                if (state.cashFundText.isBlank()) {
                    "Escribe el fondo de caja en dólares. Si no dejas suelto, usa 0."
                } else {
                    "El fondo de caja no es un monto válido. Escribe solo números, por ejemplo 50.00"
                },
                FeedbackKind.ERROR
            )
            return
        }
        _uiState.update { it.copy(savingCashFund = true) }
        viewModelScope.launch {
            updateCashFundUseCase(cents).fold(
                onSuccess = {
                    _uiState.update {
                        it.copy(
                            savingCashFund = false,
                            cashFundText = Money.formatPlain(cents)
                        )
                    }
                    postFeedback("Fondo de caja guardado: ${Money.format(cents)}.", FeedbackKind.SUCCESS)
                },
                onFailure = { error ->
                    _uiState.update { it.copy(savingCashFund = false) }
                    postFeedback(error.message ?: "No se pudo guardar el fondo de caja.", FeedbackKind.ERROR)
                }
            )
        }
    }

    // ---------------------------------------------------------------- Usuarios

    fun createUser(username: String, displayName: String, role: UserRole, password: String) {
        val actor = sessionManager.currentUser.value ?: return
        if (_uiState.value.userActionInProgress) return
        _uiState.update { it.copy(userActionInProgress = true) }
        viewModelScope.launch {
            authRepository.createUser(actor, username, displayName, role, password).fold(
                onSuccess = { user ->
                    _uiState.update { it.copy(userActionInProgress = false) }
                    postFeedback(
                        "Usuario creado: ${user.displayName} (@${user.username}, ${user.role.label}).",
                        FeedbackKind.SUCCESS
                    )
                },
                onFailure = { error ->
                    _uiState.update { it.copy(userActionInProgress = false) }
                    postFeedback(error.message ?: "No se pudo crear el usuario.", FeedbackKind.ERROR)
                }
            )
        }
    }

    fun changePassword(userId: Long, newPassword: String) {
        val actor = sessionManager.currentUser.value ?: return
        if (_uiState.value.userActionInProgress) return
        _uiState.update { it.copy(userActionInProgress = true) }
        viewModelScope.launch {
            authRepository.changePassword(actor, userId, newPassword).fold(
                onSuccess = {
                    _uiState.update { it.copy(userActionInProgress = false) }
                    val target = _uiState.value.users.firstOrNull { it.id == userId }
                    postFeedback(
                        "Contraseña actualizada para ${target?.displayName ?: "el usuario"}. " +
                            "Si cambiaste tu propia contraseña, úsala en el próximo inicio de sesión.",
                        FeedbackKind.SUCCESS
                    )
                },
                onFailure = { error ->
                    _uiState.update { it.copy(userActionInProgress = false) }
                    postFeedback(error.message ?: "No se pudo cambiar la contraseña.", FeedbackKind.ERROR)
                }
            )
        }
    }

    fun setUserActive(user: User, active: Boolean) {
        val actor = sessionManager.currentUser.value ?: return
        if (_uiState.value.userActionInProgress) return
        _uiState.update { it.copy(userActionInProgress = true) }
        viewModelScope.launch {
            authRepository.setUserActive(actor, user.id, active).fold(
                onSuccess = {
                    _uiState.update { it.copy(userActionInProgress = false) }
                    postFeedback(
                        if (active) {
                            "Usuario ${user.displayName} activado. Ya puede iniciar sesión."
                        } else {
                            "Usuario ${user.displayName} desactivado. No podrá iniciar sesión hasta que lo reactives."
                        },
                        FeedbackKind.SUCCESS
                    )
                },
                onFailure = { error ->
                    _uiState.update { it.copy(userActionInProgress = false) }
                    postFeedback(error.message ?: "No se pudo actualizar el usuario.", FeedbackKind.ERROR)
                }
            )
        }
    }

    // ---------------------------------------------------------------- Respaldos

    fun exportBackup(uri: Uri) {
        val actor = sessionManager.currentUser.value ?: return
        if (_uiState.value.exporting) return
        _uiState.update { it.copy(exporting = true, feedback = null) }
        viewModelScope.launch {
            backupRepository.exportBackup(actor, uri).fold(
                onSuccess = { record ->
                    _uiState.update { it.copy(exporting = false) }
                    postFeedback(
                        "Respaldo exportado: ${record.fileName} (${formatSize(record.sizeBytes)}). " +
                            "Guárdalo en un lugar seguro; puedes copiarlo a una PC o a la nube.",
                        FeedbackKind.SUCCESS
                    )
                    refreshAutoBackupInfo()
                },
                onFailure = { error ->
                    _uiState.update { it.copy(exporting = false) }
                    postFeedback(error.message ?: "No se pudo exportar el respaldo.", FeedbackKind.ERROR)
                }
            )
        }
    }

    fun importBackup(uri: Uri) {
        val actor = sessionManager.currentUser.value ?: return
        if (_uiState.value.importing) return
        _uiState.update { it.copy(importing = true, feedback = null) }
        viewModelScope.launch {
            backupRepository.importBackup(actor, uri).fold(
                onSuccess = { summary ->
                    _uiState.update { it.copy(importing = false) }
                    sessionManager.logout(
                        "Respaldo restaurado: ${summary.products} prendas, ${summary.sales} ventas, " +
                            "${summary.saleItems} prendas vendidas y ${summary.users} usuarios. " +
                            "Inicia sesión con un usuario del respaldo restaurado."
                    )
                },
                onFailure = { error ->
                    _uiState.update { it.copy(importing = false) }
                    postFeedback(
                        error.message ?: "No se pudo restaurar el respaldo. No se cambió ningún dato.",
                        FeedbackKind.ERROR
                    )
                }
            )
        }
    }

    fun restoreAutoBackup() {
        val actor = sessionManager.currentUser.value ?: return
        if (_uiState.value.importing) return
        _uiState.update { it.copy(importing = true, feedback = null) }
        viewModelScope.launch {
            backupRepository.restoreAutoBackup(actor).fold(
                onSuccess = { summary ->
                    _uiState.update { it.copy(importing = false) }
                    sessionManager.logout(
                        "Copia automática restaurada: ${summary.products} prendas, ${summary.sales} ventas y " +
                            "${summary.users} usuarios. Inicia sesión con un usuario del respaldo restaurado."
                    )
                },
                onFailure = { error ->
                    _uiState.update { it.copy(importing = false) }
                    postFeedback(
                        error.message ?: "No se pudo restaurar la copia automática. No se cambió ningún dato.",
                        FeedbackKind.ERROR
                    )
                }
            )
        }
    }

    fun createAutoBackupNow() {
        if (_uiState.value.autoBackupWorking) return
        _uiState.update { it.copy(autoBackupWorking = true, feedback = null) }
        viewModelScope.launch {
            backupRepository.writeAutoBackup().fold(
                onSuccess = { record ->
                    _uiState.update { it.copy(autoBackupWorking = false) }
                    postFeedback(
                        "Copia automática interna actualizada (${formatSize(record.sizeBytes)}). " +
                            "Puedes restaurarla desde esta misma pantalla si algún día lo necesitas.",
                        FeedbackKind.SUCCESS
                    )
                    refreshAutoBackupInfo()
                },
                onFailure = { error ->
                    _uiState.update { it.copy(autoBackupWorking = false) }
                    postFeedback(error.message ?: "No se pudo crear la copia automática.", FeedbackKind.ERROR)
                }
            )
        }
    }

    private fun refreshAutoBackupInfo() {
        val file = File(context.filesDir, "$BACKUP_DIR/$AUTO_BACKUP_FILE")
        val exists = file.exists()
        _uiState.update {
            it.copy(
                autoBackupExists = exists,
                autoBackupModifiedMillis = if (exists) file.lastModified() else null
            )
        }
    }

    private fun formatSize(bytes: Long): String = when {
        bytes >= 1024L * 1024L -> String.format(java.util.Locale.US, "%.2f MB", bytes / (1024.0 * 1024.0))
        bytes >= 1024L -> String.format(java.util.Locale.US, "%.1f KB", bytes / 1024.0)
        else -> "$bytes B"
    }

    companion object {
        private const val BACKUP_DIR = "respaldos"
        private const val AUTO_BACKUP_FILE = "auto_ultimo.json"
    }
}
