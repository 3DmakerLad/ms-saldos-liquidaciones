package com.mssaldos.liquidaciones.ui.dashboard

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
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
import kotlinx.coroutines.flow.stateIn
import java.time.Clock
import javax.inject.Inject

data class DashboardUiState(
    val loading: Boolean = true,
    val report: ReportSummary? = null,
    val error: String? = null
)

/**
 * KPIs del inicio: stock disponible, prendas vendidas, ventas de hoy y efectivo esperado en caja
 * (fondo de caja para dar suelto + ventas de hoy). Se actualiza solo cuando cambian los datos.
 */
@HiltViewModel
class DashboardViewModel @Inject constructor(
    productRepository: ProductRepository,
    saleRepository: SaleRepository,
    settingsRepository: SettingsRepository,
    private val clock: Clock
) : ViewModel() {

    val uiState: StateFlow<DashboardUiState> = combine(
        productRepository.observeProducts(),
        saleRepository.observeSales(),
        settingsRepository.settings
    ) { products, sales, settings ->
        DashboardUiState(
            loading = false,
            report = ReportCalculator.build(
                products = products,
                sales = sales,
                saleItems = emptyList(),
                cashFundCents = settings.cashFundCents,
                nowMillis = clock.millis(),
                zone = clock.zone
            )
        )
    }.catch {
        emit(DashboardUiState(loading = false, error = "No se pudieron cargar los indicadores."))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState()
    )
}
