package com.mssaldos.liquidaciones.ui.inventory

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.mssaldos.liquidaciones.domain.model.FeedbackKind
import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.Product
import com.mssaldos.liquidaciones.domain.model.ProductStatus
import com.mssaldos.liquidaciones.domain.model.UiFeedback
import com.mssaldos.liquidaciones.domain.repository.ProductRepository
import com.mssaldos.liquidaciones.domain.session.SessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Clock
import javax.inject.Inject

/** Filtro de estado del inventario. */
enum class StockFilter(val label: String) {
    ALL("Todas"),
    AVAILABLE("Disponibles"),
    SOLD("Vendidas")
}

data class InventoryFilterState(
    val query: String = "",
    val origin: Origin? = null,
    val status: StockFilter = StockFilter.ALL
)

data class InventoryUiState(
    val loading: Boolean = true,
    val products: List<Product> = emptyList(),
    val filtered: List<Product> = emptyList(),
    val filter: InventoryFilterState = InventoryFilterState(),
    val total: Int = 0,
    val available: Int = 0,
    val sold: Int = 0,
    val feedback: UiFeedback? = null
)

/**
 * Inventario: lista todas las prendas y aplica búsqueda y filtros por origen/estado en memoria.
 * Solo el administrador puede editar o eliminar prendas (también se valida en el repositorio).
 */
@HiltViewModel
class InventoryViewModel @Inject constructor(
    private val productRepository: ProductRepository,
    private val sessionManager: SessionManager,
    private val clock: Clock
) : ViewModel() {

    private val filterState = MutableStateFlow(InventoryFilterState())
    private val feedbackState = MutableStateFlow<UiFeedback?>(null)

    val uiState: StateFlow<InventoryUiState> = combine(
        productRepository.observeProducts(),
        filterState,
        feedbackState
    ) { products, filter, feedback ->
        val query = filter.query.trim().lowercase()
        val filtered = products.filter { product ->
            val matchesStatus = when (filter.status) {
                StockFilter.ALL -> true
                StockFilter.AVAILABLE -> product.status == ProductStatus.AVAILABLE
                StockFilter.SOLD -> product.status == ProductStatus.SOLD
            }
            val matchesOrigin = filter.origin == null || product.origin == filter.origin
            val matchesQuery = query.isEmpty() ||
                product.code.lowercase().contains(query) ||
                product.description.lowercase().contains(query)
            matchesStatus && matchesOrigin && matchesQuery
        }.sortedWith(
            compareByDescending<Product> { it.status == ProductStatus.AVAILABLE }
                .thenByDescending { it.entryAt }
        )

        InventoryUiState(
            loading = false,
            products = products,
            filtered = filtered,
            filter = filter,
            total = products.size,
            available = products.count { it.status == ProductStatus.AVAILABLE },
            sold = products.count { it.status == ProductStatus.SOLD },
            feedback = feedback
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = InventoryUiState()
    )

    fun setQuery(value: String) {
        filterState.update { it.copy(query = value) }
    }

    fun setOriginFilter(origin: Origin?) {
        filterState.update { it.copy(origin = origin) }
    }

    fun setStatusFilter(status: StockFilter) {
        filterState.update { it.copy(status = status) }
    }

    fun clearFilters() {
        filterState.update { InventoryFilterState(query = it.query) }
    }

    fun clearFeedback() {
        feedbackState.value = null
    }

    fun updateProduct(product: Product, description: String, basePriceCents: Long, origin: Origin) {
        val actor = sessionManager.currentUser.value ?: return
        feedbackState.value = null
        viewModelScope.launch {
            productRepository.update(
                actor = actor,
                productId = product.id,
                description = description,
                basePriceCents = basePriceCents,
                origin = origin,
                updatedAt = clock.millis()
            ).fold(
                onSuccess = {
                    feedbackState.value = UiFeedback("Prenda ${product.code} actualizada.", FeedbackKind.SUCCESS)
                },
                onFailure = { error ->
                    feedbackState.value = UiFeedback(
                        error.message ?: "No se pudo actualizar la prenda.",
                        FeedbackKind.ERROR
                    )
                }
            )
        }
    }

    fun deleteProduct(product: Product) {
        val actor = sessionManager.currentUser.value ?: return
        feedbackState.value = null
        viewModelScope.launch {
            productRepository.delete(actor, product.id).fold(
                onSuccess = {
                    feedbackState.value = UiFeedback(
                        "Prenda ${product.code} eliminada. Su código queda libre para volver a registrarlo.",
                        FeedbackKind.SUCCESS
                    )
                },
                onFailure = { error ->
                    feedbackState.value = UiFeedback(
                        error.message ?: "No se pudo eliminar la prenda.",
                        FeedbackKind.ERROR
                    )
                }
            )
        }
    }
}
