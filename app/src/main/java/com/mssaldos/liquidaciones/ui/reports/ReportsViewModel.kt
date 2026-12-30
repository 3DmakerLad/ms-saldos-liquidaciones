package com.mssaldos.liquidaciones.ui.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mssaldos.liquidaciones.domain.model.CashCount
import com.mssaldos.liquidaciones.domain.model.FeedbackKind
import com.mssaldos.liquidaciones.domain.model.Product
import com.mssaldos.liquidaciones.domain.model.ProductStatus
import com.mssaldos.liquidaciones.domain.model.Sale
import com.mssaldos.liquidaciones.domain.model.SaleItem
import com.mssaldos.liquidaciones.domain.model.UiFeedback
import com.mssaldos.liquidaciones.domain.repository.CashCountRepository
import com.mssaldos.liquidaciones.domain.repository.ProductRepository
import com.mssaldos.liquidaciones.domain.repository.SaleRepository
import com.mssaldos.liquidaciones.domain.repository.SettingsRepository
import com.mssaldos.liquidaciones.domain.session.SessionManager
import com.mssaldos.liquidaciones.domain.usecase.reports.ReportCalculator
import com.mssaldos.liquidaciones.domain.usecase.reports.ReportExports
import com.mssaldos.liquidaciones.domain.usecase.reports.ReportSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Clock
import java.time.ZoneId
import javax.inject.Inject

/** Fila del listado de prendas vendidas en Reportes. */
data class SoldGarmentRow(
    val product: Product,
    val sale: Sale?,
    val saleItem: SaleItem?
) {
    val soldAt: Long get() = product.soldAt ?: sale?.createdAt ?: 0L
    val soldPriceCents: Long? get() = saleItem?.salePriceCents
}

data class ReportsUiState(
    val loading: Boolean = true,
    val report: ReportSummary? = null,
    val soldGarments: List<SoldGarmentRow> = emptyList(),
    val soldFiltered: List<SoldGarmentRow> = emptyList(),
    val sales: List<Sale> = emptyList(),
    val cashCounts: List<CashCount> = emptyList(),
    val searchQuery: String = "",
    val busy: Boolean = false,
    val feedback: UiFeedback? = null,
    val error: String? = null
)

/**
 * Reportes (solo administrador): stock, prendas vendidas, totales por día/semana/mes/histórico,
 * ventas y stock por origen, métodos de pago, estado de caja de hoy (fondo + ventas en efectivo),
 * arqueos de caja, ganancia estimada, compartir/exportar y anular ventas.
 * Se recalcula automáticamente cuando cambia cualquier dato.
 */
@HiltViewModel
class ReportsViewModel @Inject constructor(
    productRepository: ProductRepository,
    private val saleRepository: SaleRepository,
    private val cashCountRepository: CashCountRepository,
    settingsRepository: SettingsRepository,
    private val sessionManager: SessionManager,
    private val clock: Clock
) : ViewModel() {

    private data class ReportsInput(
        val products: List<Product>,
        val sales: List<Sale>,
        val saleItems: List<SaleItem>,
        val cashFundCents: Long,
        val cashCounts: List<CashCount>
    )

    private val searchQuery = MutableStateFlow("")
    private val busy = MutableStateFlow(false)
    private val feedback = MutableStateFlow<UiFeedback?>(null)

    private val inputFlow = combine(
        productRepository.observeProducts(),
        saleRepository.observeSales(),
        saleRepository.observeSaleItems(),
        settingsRepository.settings,
        cashCountRepository.observeCounts()
    ) { products, sales, saleItems, settings, cashCounts ->
        ReportsInput(products, sales, saleItems, settings.cashFundCents, cashCounts)
    }

    val uiState: StateFlow<ReportsUiState> = combine(
        inputFlow,
        searchQuery,
        busy,
        feedback
    ) { input, query, isBusy, feedbackValue ->
        buildState(input, query, isBusy, feedbackValue)
    }
        .catch {
            emit(ReportsUiState(loading = false, error = "No se pudieron calcular los reportes."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ReportsUiState()
        )

    private fun buildState(
        input: ReportsInput,
        query: String,
        isBusy: Boolean,
        feedbackValue: UiFeedback?
    ): ReportsUiState {
        val salesById = input.sales.associateBy { it.id }
        val itemsByProduct = input.saleItems.associateBy { it.productId }
        val soldGarments = input.products
            .filter { it.status == ProductStatus.SOLD }
            .sortedByDescending { it.soldAt ?: 0L }
            .map { product ->
                SoldGarmentRow(
                    product = product,
                    sale = product.saleId?.let { salesById[it] },
                    saleItem = itemsByProduct[product.id]
                )
            }
        val cleanQuery = query.trim().lowercase()
        val soldFiltered = if (cleanQuery.isEmpty()) {
            soldGarments
        } else {
            soldGarments.filter { row ->
                row.product.code.lowercase().contains(cleanQuery) ||
                    row.product.description.lowercase().contains(cleanQuery) ||
                    (row.sale?.sellerName?.lowercase()?.contains(cleanQuery) == true)
            }
        }

        return ReportsUiState(
            loading = false,
            report = ReportCalculator.build(
                products = input.products,
                sales = input.sales,
                saleItems = input.saleItems,
                cashFundCents = input.cashFundCents,
                nowMillis = clock.millis(),
                zone = clock.zone
            ),
            soldGarments = soldGarments,
            soldFiltered = soldFiltered,
            sales = input.sales.sortedWith(compareByDescending<Sale> { it.createdAt }.thenByDescending { it.id }),
            cashCounts = input.cashCounts,
            searchQuery = query,
            busy = isBusy,
            feedback = feedbackValue
        )
    }

    fun setSearchQuery(value: String) {
        searchQuery.value = value
    }

    fun clearFeedback() {
        feedback.value = null
    }

    /** Resumen del día listo para compartir por WhatsApp u otra app. */
    fun dailySummaryText(): String? {
        val report = uiState.value.report ?: return null
        return ReportExports.dailySummaryText(report, clock.millis(), clock.zone)
    }

    /** Genera el CSV de ventas y lo entrega al llamador (para guardarlo con el selector de archivos). */
    fun prepareCsv(onReady: (String) -> Unit) {
        viewModelScope.launch {
            runCatching {
                ReportExports.salesCsv(
                    sales = saleRepository.getAllSales(),
                    saleItems = saleRepository.getAllSaleItems(),
                    zone = clock.zone
                )
            }.fold(
                onSuccess = { csv ->
                    feedback.value = UiFeedback("CSV listo: elige dónde guardarlo.", FeedbackKind.INFO)
                    onReady(csv)
                },
                onFailure = { error ->
                    feedback.value = UiFeedback(
                        error.message ?: "No se pudo generar el CSV.",
                        FeedbackKind.ERROR
                    )
                }
            )
        }
    }

    fun registerCashCount(countedCents: Long, note: String?) {
        val actor = sessionManager.currentUser.value ?: run {
            feedback.value = UiFeedback("Tu sesión terminó. Vuelve a iniciar sesión.", FeedbackKind.ERROR)
            return
        }
        if (busy.value) return
        busy.value = true
        viewModelScope.launch {
            cashCountRepository.registerCount(actor, countedCents, note, clock.millis()).fold(
                onSuccess = { count ->
                    val difference = count.differenceCents
                    val detail = when {
                        difference > 0 -> "sobrante de ${com.mssaldos.liquidaciones.domain.model.Money.format(difference)}"
                        difference < 0 -> "faltante de ${com.mssaldos.liquidaciones.domain.model.Money.format(-difference)}"
                        else -> "cuadra exacto"
                    }
                    feedback.value = UiFeedback("Arqueo guardado: $detail.", FeedbackKind.SUCCESS)
                },
                onFailure = { error ->
                    feedback.value = UiFeedback(
                        error.message ?: "No se pudo guardar el arqueo.",
                        FeedbackKind.ERROR
                    )
                }
            )
            busy.value = false
        }
    }

    fun voidSale(saleId: Long, reason: String) {
        val actor = sessionManager.currentUser.value ?: run {
            feedback.value = UiFeedback("Tu sesión terminó. Vuelve a iniciar sesión.", FeedbackKind.ERROR)
            return
        }
        if (busy.value) return
        busy.value = true
        viewModelScope.launch {
            saleRepository.voidSale(actor, saleId, reason, clock.millis()).fold(
                onSuccess = { sale ->
                    feedback.value = UiFeedback(
                        "Venta #${sale.id} anulada. Las prendas volvieron a estar disponibles.",
                        FeedbackKind.SUCCESS
                    )
                },
                onFailure = { error ->
                    feedback.value = UiFeedback(
                        error.message ?: "No se pudo anular la venta.",
                        FeedbackKind.ERROR
                    )
                }
            )
            busy.value = false
        }
    }

    /** Zona horaria del equipo, usada por la pantalla para formatear el resumen. */
    val zone: ZoneId get() = clock.zone
}
