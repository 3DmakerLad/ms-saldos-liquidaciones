package com.mssaldos.liquidaciones.ui.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mssaldos.liquidaciones.domain.model.Product
import com.mssaldos.liquidaciones.domain.model.ProductStatus
import com.mssaldos.liquidaciones.domain.model.Sale
import com.mssaldos.liquidaciones.domain.model.SaleItem
import com.mssaldos.liquidaciones.domain.repository.ProductRepository
import com.mssaldos.liquidaciones.domain.repository.SaleRepository
import com.mssaldos.liquidaciones.domain.repository.SettingsRepository
import com.mssaldos.liquidaciones.domain.usecase.reports.ReportCalculator
import com.mssaldos.liquidaciones.domain.usecase.reports.ReportSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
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
    val error: String? = null
)

/**
 * Reportes (solo administrador): stock, prendas vendidas, totales por día/semana/mes/histórico,
 * ventas y stock por origen, y estado de caja de hoy (fondo + ventas en efectivo).
 * Se recalcula automáticamente cuando cambia cualquier dato.
 */
@HiltViewModel
class ReportsViewModel @Inject constructor(
    productRepository: ProductRepository,
    saleRepository: SaleRepository,
    settingsRepository: SettingsRepository,
    private val clock: Clock
) : ViewModel() {

    private data class ReportsInput(
        val products: List<Product>,
        val sales: List<Sale>,
        val saleItems: List<SaleItem>,
        val cashFundCents: Long
    )

    private val inputFlow = combine(
        productRepository.observeProducts(),
        saleRepository.observeSales(),
        saleRepository.observeSaleItems(),
        settingsRepository.settings
    ) { products, sales, saleItems, settings ->
        ReportsInput(products, sales, saleItems, settings.cashFundCents)
    }

    val uiState: StateFlow<ReportsUiState> = inputFlow
        .map { input -> buildState(input) }
        .catch {
            emit(ReportsUiState(loading = false, error = "No se pudieron calcular los reportes."))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = ReportsUiState()
        )

    private fun buildState(input: ReportsInput): ReportsUiState {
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
            soldGarments = soldGarments
        )
    }
}
