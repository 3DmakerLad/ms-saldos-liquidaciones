package com.mssaldos.liquidaciones.ui.imports

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mssaldos.liquidaciones.data.excel.InventoryImportParser
import com.mssaldos.liquidaciones.domain.model.ImportPreview
import com.mssaldos.liquidaciones.domain.model.ImportSummary
import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.ParsedImport
import com.mssaldos.liquidaciones.domain.model.UserRole
import com.mssaldos.liquidaciones.domain.session.SessionManager
import com.mssaldos.liquidaciones.domain.usecase.inventory.BuildImportPreviewUseCase
import com.mssaldos.liquidaciones.domain.usecase.inventory.ImportProductsUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

enum class ImportPhase { IDLE, LOADING, PREVIEW, IMPORTING, DONE }

data class ImportExcelUiState(
    val phase: ImportPhase = ImportPhase.IDLE,
    val fileName: String? = null,
    val preview: ImportPreview? = null,
    val defaultOrigin: Origin = Origin.MS_STORE,
    val updateExisting: Boolean = false,
    val fatalError: String? = null,
    val actionError: String? = null,
    val summary: ImportSummary? = null
)

/**
 * Importación de inventario desde Excel (.xlsx) o CSV.
 *
 * Flujo: elegir archivo → leer y validar (vista previa) → elegir origen por defecto y si se
 * actualizan existentes → importar. Las filas con error nunca se importan; las prendas ya
 * vendidas no se modifican.
 */
@HiltViewModel
class ImportExcelViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    private val parser: InventoryImportParser,
    private val buildImportPreview: BuildImportPreviewUseCase,
    private val importProducts: ImportProductsUseCase,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(ImportExcelUiState())
    val uiState: StateFlow<ImportExcelUiState> = _uiState.asStateFlow()

    private var parsedRows: ParsedImport? = null

    fun loadFile(uri: Uri) {
        _uiState.update {
            ImportExcelUiState(phase = ImportPhase.LOADING, defaultOrigin = it.defaultOrigin)
        }
        parsedRows = null
        viewModelScope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    val name = queryDisplayName(uri) ?: "archivo"
                    val bytes = context.contentResolver.openInputStream(uri)?.use { stream ->
                        stream.readBytes()
                    } ?: error("No se pudo abrir el archivo elegido.")
                    if (bytes.size > MAX_FILE_BYTES) {
                        error("El archivo es demasiado grande (máximo 15 MB).")
                    }
                    name to bytes
                }
            }
            result.fold(
                onSuccess = { (name, bytes) ->
                    if (!name.contains('.')) {
                        // Sin extensión: se intenta detectar por contenido (ZIP = xlsx, si no CSV).
                        _uiState.update { it.copy(fileName = name) }
                    }
                    viewModelScope.launch {
                        val parsed = withContext(Dispatchers.Default) { parser.parse(name, bytes) }
                        parsedRows = parsed
                        if (parsed.fatalError != null) {
                            _uiState.update {
                                it.copy(phase = ImportPhase.IDLE, fatalError = parsed.fatalError, fileName = name)
                            }
                        } else {
                            buildPreviewForCurrentOrigin(name, parsed)
                        }
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            phase = ImportPhase.IDLE,
                            fatalError = error.message ?: "No se pudo leer el archivo."
                        )
                    }
                }
            )
        }
    }

    private suspend fun buildPreviewForCurrentOrigin(fileName: String, parsed: ParsedImport) {
        val origin = _uiState.value.defaultOrigin
        val preview = runCatching {
            buildImportPreview(fileName = fileName, parsed = parsed, defaultOrigin = origin)
        }.getOrElse { error ->
            _uiState.update {
                it.copy(
                    phase = ImportPhase.IDLE,
                    fatalError = "No se pudo validar el archivo: ${error.message ?: "error desconocido"}"
                )
            }
            return
        }
        _uiState.update {
            it.copy(phase = ImportPhase.PREVIEW, preview = preview, fatalError = null)
        }
    }

    /** Cambia el origen que se usa en las filas que no traen columna "origen" y recalcula la vista previa. */
    fun setDefaultOrigin(origin: Origin) {
        if (_uiState.value.defaultOrigin == origin) return
        _uiState.update { it.copy(defaultOrigin = origin, preview = null, actionError = null) }
        val parsed = parsedRows ?: return
        val fileName = _uiState.value.fileName ?: "archivo"
        viewModelScope.launch {
            buildPreviewForCurrentOrigin(fileName, parsed)
        }
    }

    fun setUpdateExisting(value: Boolean) {
        _uiState.update { it.copy(updateExisting = value, actionError = null) }
    }

    fun clearActionError() {
        _uiState.update { it.copy(actionError = null) }
    }

    fun importNow() {
        val state = _uiState.value
        val preview = state.preview ?: return
        if (state.phase != ImportPhase.PREVIEW) return
        val actor = sessionManager.currentUser.value
        if (actor == null || actor.role != UserRole.ADMIN) {
            _uiState.update { it.copy(actionError = "Solo el administrador puede importar inventario.") }
            return
        }
        if (!preview.canImport(state.updateExisting)) {
            _uiState.update { it.copy(actionError = "No hay filas válidas para importar con las opciones actuales.") }
            return
        }

        _uiState.update { it.copy(phase = ImportPhase.IMPORTING, actionError = null) }
        viewModelScope.launch {
            runCatching { importProducts(preview, state.updateExisting) }.fold(
                onSuccess = { summary ->
                    _uiState.update {
                        it.copy(phase = ImportPhase.DONE, summary = summary, preview = null, actionError = null)
                    }
                },
                onFailure = { error ->
                    _uiState.update {
                        it.copy(
                            phase = ImportPhase.PREVIEW,
                            actionError = error.message ?: "No se pudo completar la importación."
                        )
                    }
                }
            )
        }
    }

    fun reset() {
        parsedRows = null
        _uiState.update {
            ImportExcelUiState(defaultOrigin = it.defaultOrigin)
        }
    }

    fun dismissFatalError() {
        _uiState.update { it.copy(fatalError = null) }
    }

    private fun queryDisplayName(uri: Uri): String? {
        var name: String? = null
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (index >= 0) name = cursor.getString(index)
            }
        }
        return name
    }

    companion object {
        private const val MAX_FILE_BYTES = 15 * 1024 * 1024
    }
}
