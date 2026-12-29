package com.mssaldos.liquidaciones.ui.verifier

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mssaldos.liquidaciones.domain.model.VerifyResult
import com.mssaldos.liquidaciones.domain.usecase.inventory.VerifyCodeUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class VerifierUiState(
    val code: String = "",
    val checking: Boolean = false,
    val result: VerifyResult? = null
)

/**
 * Verificador de códigos: consulta si una etiqueta no está registrada, está disponible
 * (con sus datos y precio) o ya fue vendida (con datos de la venta).
 */
@HiltViewModel
class VerifierViewModel @Inject constructor(
    private val verifyCodeUseCase: VerifyCodeUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(VerifierUiState())
    val uiState: StateFlow<VerifierUiState> = _uiState.asStateFlow()

    fun onCodeChange(value: String) {
        _uiState.update { it.copy(code = value) }
    }

    fun onCodeDetected(rawCode: String) {
        verify(rawCode)
    }

    fun verify(rawCode: String? = null) {
        val clean = (rawCode ?: _uiState.value.code).trim()
        if (clean.isEmpty()) {
            _uiState.update { it.copy(code = "", result = VerifyResult.NotFound("")) }
            return
        }
        if (_uiState.value.checking) return
        _uiState.update { it.copy(code = clean, checking = true) }
        viewModelScope.launch {
            val result = verifyCodeUseCase(clean)
            _uiState.update { state ->
                // Si el usuario ya escribió otro código mientras se consultaba, no pisar el campo.
                state.copy(checking = false, result = result, code = state.code)
            }
        }
    }

    fun clear() {
        _uiState.value = VerifierUiState()
    }
}
