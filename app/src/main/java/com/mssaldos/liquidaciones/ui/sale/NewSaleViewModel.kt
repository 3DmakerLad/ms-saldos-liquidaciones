package com.mssaldos.liquidaciones.ui.sale

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mssaldos.liquidaciones.domain.model.FeedbackKind
import com.mssaldos.liquidaciones.domain.model.Money
import com.mssaldos.liquidaciones.domain.model.PaymentMethod
import com.mssaldos.liquidaciones.domain.model.ProductStatus
import com.mssaldos.liquidaciones.domain.model.Sale
import com.mssaldos.liquidaciones.domain.model.SaleDraftItem
import com.mssaldos.liquidaciones.domain.model.UiFeedback
import com.mssaldos.liquidaciones.domain.repository.ConfirmSaleResult
import com.mssaldos.liquidaciones.domain.repository.ProductRepository
import com.mssaldos.liquidaciones.domain.repository.SettingsRepository
import com.mssaldos.liquidaciones.domain.session.SessionManager
import com.mssaldos.liquidaciones.domain.usecase.sales.ConfirmSaleUseCase
import com.mssaldos.liquidaciones.domain.usecase.sales.SaleMath
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class NewSaleUiState(
    val codeInput: String = "",
    val checkingCode: Boolean = false,
    val addingFeedback: UiFeedback? = null,
    val items: List<SaleDraftItem> = emptyList(),
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val cashText: String = "",
    val cashFundCents: Long = 0L,
    val confirming: Boolean = false,
    val saleError: String? = null,
    val completedSale: Sale? = null
) {
    val totalCents: Long get() = items.sumOf { it.salePriceCents }

    /** Efectivo recibido según el texto escrito (0 si está vacío o no es válido). */
    val cashReceivedCents: Long get() = Money.parseToCents(cashText) ?: 0L

    val changeCents: Long get() = SaleMath.changeCents(totalCents, cashReceivedCents)

    val missingCents: Long get() = SaleMath.missingCents(totalCents, cashReceivedCents)

    val cashEnough: Boolean get() = items.isNotEmpty() && SaleMath.isCashEnough(totalCents, cashReceivedCents)

    val isCash: Boolean get() = paymentMethod == PaymentMethod.CASH

    /** Solo las ventas en efectivo aumentan el efectivo esperado en caja. */
    val expectedCashAfterSaleCents: Long
        get() = if (isCash) SaleMath.expectedCashInDrawer(cashFundCents, totalCents) else cashFundCents
}

/**
 * Nueva venta: carrito por escaneo, ajuste de precio por ítem (Administrador y Empleado; queda
 * registrado quién lo cambió), efectivo recibido/vuelto y confirmación atómica que descuenta stock.
 */
@HiltViewModel
class NewSaleViewModel @Inject constructor(
    private val productRepository: ProductRepository,
    private val settingsRepository: SettingsRepository,
    private val confirmSaleUseCase: ConfirmSaleUseCase,
    private val sessionManager: SessionManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(NewSaleUiState())
    val uiState: StateFlow<NewSaleUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            settingsRepository.settings.collect { settings ->
                _uiState.update { it.copy(cashFundCents = settings.cashFundCents) }
            }
        }
    }

    // ---------------------------------------------------------------- Escaneo / agregar

    fun onCodeChange(value: String) {
        _uiState.update { it.copy(codeInput = value) }
    }

    fun clearAddingFeedback() {
        _uiState.update { it.copy(addingFeedback = null) }
    }

    fun clearSaleError() {
        _uiState.update { it.copy(saleError = null) }
    }

    /**
     * Agrega una prenda al carrito a partir de su código. Si [rawCode] es null usa el texto del campo.
     * Rechaza códigos no registrados, prendas ya vendidas y prendas repetidas en la misma venta.
     */
    fun addCode(rawCode: String? = null) {
        val state = _uiState.value
        if (state.checkingCode || state.confirming) return
        val clean = (rawCode ?: state.codeInput).trim()
        if (clean.isEmpty()) {
            _uiState.update {
                it.copy(addingFeedback = UiFeedback("Escanea, escribe o usa el lector Bluetooth para agregar una prenda.", FeedbackKind.INFO))
            }
            return
        }

        _uiState.update {
            it.copy(
                codeInput = clean,
                checkingCode = true,
                addingFeedback = null,
                saleError = null
            )
        }

        viewModelScope.launch {
            val product = productRepository.getByCode(clean)
            when {
                product == null -> {
                    _uiState.update {
                        it.copy(
                            checkingCode = false,
                            codeInput = clean,
                            addingFeedback = UiFeedback(
                                "El código \"$clean\" no está registrado. Regístralo primero en Escanear entrada.",
                                FeedbackKind.ERROR
                            )
                        )
                    }
                }

                product.status == ProductStatus.SOLD -> {
                    _uiState.update {
                        it.copy(
                            checkingCode = false,
                            codeInput = clean,
                            addingFeedback = UiFeedback(
                                "La prenda ${product.code} (${product.description}) ya fue vendida. No se puede agregar a otra venta.",
                                FeedbackKind.ERROR
                            )
                        )
                    }
                }

                _uiState.value.items.any { it.productId == product.id } -> {
                    _uiState.update {
                        it.copy(
                            checkingCode = false,
                            codeInput = "",
                            addingFeedback = UiFeedback(
                                "La prenda ${product.code} ya está en esta venta.",
                                FeedbackKind.ERROR
                            )
                        )
                    }
                }

                else -> {
                    val draft = SaleDraftItem(
                        productId = product.id,
                        code = product.code,
                        description = product.description,
                        origin = product.origin,
                        basePriceCents = product.basePriceCents,
                        costCents = product.costCents,
                        salePriceCents = product.basePriceCents
                    )
                    _uiState.update { current ->
                        // Revalidar por si el carrito cambió mientras se consultaba el código.
                        if (current.items.any { it.productId == product.id }) {
                            current.copy(
                                checkingCode = false,
                                codeInput = "",
                                addingFeedback = UiFeedback("La prenda ${product.code} ya está en esta venta.", FeedbackKind.ERROR)
                            )
                        } else {
                            current.copy(
                                checkingCode = false,
                                codeInput = "",
                                items = current.items + draft,
                                addingFeedback = UiFeedback(
                                    "Agregada: ${product.description} · ${Money.format(product.basePriceCents)}",
                                    FeedbackKind.SUCCESS
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    // ---------------------------------------------------------------- Carrito

    fun removeItem(productId: Long) {
        _uiState.update { state ->
            state.copy(items = state.items.filterNot { it.productId == productId }, saleError = null)
        }
    }

    fun clearCart() {
        if (_uiState.value.confirming) return
        _uiState.update {
            it.copy(
                items = emptyList(),
                cashText = "",
                addingFeedback = null,
                saleError = null
            )
        }
    }

    /**
     * Cambia el precio final de una prenda del carrito. Tanto Administrador como Empleado pueden
     * hacerlo; queda guardado en el ítem quién lo ajustó. Si vuelve al precio base, se limpia la marca.
     */
    fun changeItemPrice(productId: Long, newPriceCents: Long) {
        val actor = sessionManager.currentUser.value ?: return
        if (newPriceCents < 0) {
            _uiState.update { it.copy(addingFeedback = UiFeedback("El precio no puede ser negativo.", FeedbackKind.ERROR)) }
            return
        }
        var message: UiFeedback? = null
        _uiState.update { state ->
            val item = state.items.firstOrNull { it.productId == productId }
            if (item == null) {
                state
            } else {
                val updated = item.withSalePrice(newPriceCents, actor)
                message = if (updated.priceChanged) {
                    UiFeedback(
                        "Precio de ${item.code} ajustado de ${Money.format(item.basePriceCents)} a ${Money.format(newPriceCents)} por ${actor.displayName}.",
                        FeedbackKind.INFO
                    )
                } else {
                    UiFeedback(
                        "Precio de ${item.code} restablecido a su precio base ${Money.format(item.basePriceCents)}.",
                        FeedbackKind.INFO
                    )
                }
                state.copy(
                    items = state.items.map { if (it.productId == productId) updated else it },
                    saleError = null,
                    addingFeedback = message
                )
            }
        }
    }

    // ---------------------------------------------------------------- Forma de pago

    /** Cambia entre efectivo y transferencia. Al pasar a transferencia se limpia el efectivo. */
    fun onPaymentMethodChange(method: PaymentMethod) {
        if (_uiState.value.confirming) return
        _uiState.update { state ->
            if (method == PaymentMethod.TRANSFER) {
                state.copy(paymentMethod = method, cashText = "", saleError = null)
            } else {
                state.copy(paymentMethod = method, saleError = null)
            }
        }
    }

    // ---------------------------------------------------------------- Efectivo

    fun onCashChange(value: String) {
        _uiState.update { it.copy(cashText = value, saleError = null) }
    }

    fun setExactCash() {
        val total = _uiState.value.totalCents
        if (total <= 0) return
        _uiState.update { it.copy(cashText = Money.formatPlain(total), saleError = null) }
    }

    fun setCashAmount(cents: Long) {
        _uiState.update { it.copy(cashText = Money.formatPlain(cents.coerceAtLeast(0L)), saleError = null) }
    }

    fun addCash(cents: Long) {
        if (cents <= 0) return
        _uiState.update { state ->
            val next = (state.cashReceivedCents + cents).coerceAtLeast(0L)
            state.copy(cashText = if (next == 0L) "" else Money.formatPlain(next), saleError = null)
        }
    }

    fun clearCash() {
        _uiState.update { it.copy(cashText = "", saleError = null) }
    }

    // ---------------------------------------------------------------- Confirmar

    fun confirmSale() {
        val state = _uiState.value
        if (state.confirming) return
        if (state.items.isEmpty()) {
            _uiState.update { it.copy(saleError = "Agrega al menos una prenda a la venta.") }
            return
        }
        val paymentMethod = state.paymentMethod
        var cashReceived = 0L
        if (paymentMethod == PaymentMethod.CASH) {
            val parsedCash = Money.parseToCents(state.cashText)
            if (parsedCash == null) {
                _uiState.update {
                    it.copy(
                        saleError = if (state.cashText.isBlank()) {
                            "Escribe el efectivo recibido para calcular el vuelto."
                        } else {
                            "El efectivo recibido no es un monto válido. Escribe solo números, por ejemplo 50.00"
                        }
                    )
                }
                return
            }
            if (!SaleMath.isCashEnough(state.totalCents, parsedCash)) {
                _uiState.update {
                    it.copy(
                        saleError = "El efectivo recibido no alcanza. Faltan ${Money.format(SaleMath.missingCents(state.totalCents, parsedCash))}."
                    )
                }
                return
            }
            cashReceived = parsedCash
        }
        val seller = sessionManager.currentUser.value ?: run {
            _uiState.update { it.copy(saleError = "Tu sesión terminó. Vuelve a iniciar sesión.") }
            return
        }

        _uiState.update { it.copy(confirming = true, saleError = null) }
        viewModelScope.launch {
            when (val result = confirmSaleUseCase(seller, state.items, cashReceived, paymentMethod)) {
                is ConfirmSaleResult.Success -> _uiState.update {
                    it.copy(
                        confirming = false,
                        items = emptyList(),
                        paymentMethod = PaymentMethod.CASH,
                        cashText = "",
                        codeInput = "",
                        addingFeedback = null,
                        saleError = null,
                        completedSale = result.sale
                    )
                }

                is ConfirmSaleResult.Error -> _uiState.update {
                    it.copy(confirming = false, saleError = result.message)
                }
            }
        }
    }

    fun dismissCompletedSale() {
        _uiState.update { it.copy(completedSale = null) }
    }
}
