package com.mssaldos.liquidaciones.ui.entry

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mssaldos.liquidaciones.domain.model.FeedbackKind
import com.mssaldos.liquidaciones.domain.model.Money
import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.Product
import com.mssaldos.liquidaciones.domain.model.UiFeedback
import com.mssaldos.liquidaciones.domain.repository.ProductRepository
import com.mssaldos.liquidaciones.domain.usecase.inventory.RegisterProductUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class ScanEntryUiState(
    val code: String = "",
    val description: String = "",
    val priceText: String = "",
    val costText: String = "",
    val origin: Origin = Origin.MS_STORE,
    val checkingCode: Boolean = false,
    val duplicateWarning: String? = null,
    val saving: Boolean = false,
    val feedback: UiFeedback? = null,
    val recent: List<Product> = emptyList()
)

/**
 * Registro de entrada de una prenda individual:
 *  - Recibe el código desde la cámara, el lector Bluetooth o el teclado.
 *  - Avisa si el código ya existe (no se puede duplicar).
 *  - Valida descripción, precio y origen, y registra la prenda como Disponible.
 */
@HiltViewModel
class ScanEntryViewModel @Inject constructor(
    private val productRepository: ProductRepository,
    private val registerProductUseCase: RegisterProductUseCase
) : ViewModel() {

    private val _uiState = MutableStateFlow(ScanEntryUiState())
    val uiState: StateFlow<ScanEntryUiState> = _uiState.asStateFlow()

    fun onCodeChange(value: String) {
        _uiState.update { it.copy(code = value, duplicateWarning = null) }
    }

    fun onDescriptionChange(value: String) {
        _uiState.update { it.copy(description = value) }
    }

    fun onPriceChange(value: String) {
        _uiState.update { it.copy(priceText = value) }
    }

    fun onCostChange(value: String) {
        _uiState.update { it.copy(costText = value) }
    }

    fun onOriginChange(origin: Origin) {
        _uiState.update { it.copy(origin = origin) }
    }

    fun clearFeedback() {
        _uiState.update { it.copy(feedback = null) }
    }

    /** Llega un código desde la cámara: se coloca en el formulario y se verifica si ya existe. */
    fun onCodeDetected(rawCode: String) {
        val clean = rawCode.trim()
        if (clean.isEmpty()) return
        _uiState.update { it.copy(code = clean) }
        checkDuplicate(clean)
    }

    /** El usuario confirmó el código con el lector Bluetooth, el teclado o el botón. */
    fun onSubmitCode(rawCode: String) {
        val clean = rawCode.trim()
        if (clean.isEmpty()) return
        _uiState.update { it.copy(code = clean) }
        checkDuplicate(clean)
    }

    private fun checkDuplicate(cleanCode: String) {
        _uiState.update { it.copy(checkingCode = true, duplicateWarning = null) }
        viewModelScope.launch {
            val existing = productRepository.getByCode(cleanCode)
            _uiState.update { state ->
                // Solo aplicar si el código sigue siendo el mismo (evita resultados viejos).
                if (state.code.trim() != cleanCode) {
                    state.copy(checkingCode = false)
                } else if (existing != null) {
                    state.copy(
                        checkingCode = false,
                        duplicateWarning = "El código \"$cleanCode\" ya está registrado: " +
                            "${existing.description} (${existing.status.label}). " +
                            "Usa una etiqueta distinta o búscalo en Inventario.",
                        feedback = null
                    )
                } else {
                    state.copy(
                        checkingCode = false,
                        duplicateWarning = null,
                        feedback = UiFeedback("Código disponible. Completa la descripción y el precio para registrarlo.", FeedbackKind.INFO)
                    )
                }
            }
        }
    }

    fun register() {
        val state = _uiState.value
        if (state.saving) return
        val code = state.code.trim()
        val description = state.description.trim()
        val priceCents = Money.parseToCents(state.priceText)
        val costCents = if (state.costText.isBlank()) 0L else Money.parseToCents(state.costText)

        val validationError = when {
            code.isEmpty() -> "Escanea o escribe el código de la prenda."
            state.duplicateWarning != null -> "Ese código ya está registrado. Usa una etiqueta distinta."
            description.isEmpty() -> "Escribe una descripción, por ejemplo \"Casaca jean azul M\"."
            state.priceText.isBlank() -> "Escribe el precio base en dólares."
            priceCents == null -> "El precio no es válido. Escribe solo números, por ejemplo 35.00"
            priceCents <= 0 -> "El precio base debe ser mayor a 0."
            costCents == null -> "El costo no es válido. Escríbelo solo con números o déjalo vacío."
            costCents < 0 -> "El costo no puede ser negativo."
            else -> null
        }
        if (validationError != null) {
            _uiState.update { it.copy(feedback = UiFeedback(validationError, FeedbackKind.ERROR)) }
            return
        }

        _uiState.update { it.copy(saving = true, feedback = null) }
        viewModelScope.launch {
            registerProductUseCase(
                code = code,
                description = description,
                basePriceCents = priceCents ?: 0L,
                origin = state.origin,
                costCents = costCents ?: 0L
            ).fold(
                onSuccess = { product ->
                    _uiState.update { current ->
                        current.copy(
                            saving = false,
                            code = "",
                            description = "",
                            priceText = "",
                            costText = "",
                            duplicateWarning = null,
                            feedback = UiFeedback(
                                "Prenda registrada: ${product.code} — ${product.description} · ${Money.format(product.basePriceCents)} (${product.origin.label}).",
                                FeedbackKind.SUCCESS
                            ),
                            recent = (listOf(product) + current.recent).take(10)
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update { current ->
                        current.copy(
                            saving = false,
                            feedback = UiFeedback(
                                error.message ?: "No se pudo registrar la prenda.",
                                FeedbackKind.ERROR
                            )
                        )
                    }
                }
            )
        }
    }
}
