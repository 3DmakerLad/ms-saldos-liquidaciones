package com.mssaldos.liquidaciones.testing

import com.mssaldos.liquidaciones.domain.model.ExistingProduct
import com.mssaldos.liquidaciones.domain.model.ImportedProductUpdate
import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.PaymentMethod
import com.mssaldos.liquidaciones.domain.model.PriceChange
import com.mssaldos.liquidaciones.domain.model.Product
import com.mssaldos.liquidaciones.domain.model.ProductStatus
import com.mssaldos.liquidaciones.domain.model.Sale
import com.mssaldos.liquidaciones.domain.model.SaleDraftItem
import com.mssaldos.liquidaciones.domain.model.SaleItem
import com.mssaldos.liquidaciones.domain.model.SaleStatus
import com.mssaldos.liquidaciones.domain.model.User
import com.mssaldos.liquidaciones.domain.repository.ConfirmSaleResult
import com.mssaldos.liquidaciones.domain.repository.ProductRepository
import com.mssaldos.liquidaciones.domain.repository.SaleRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map

/** Repositorio de productos en memoria para pruebas JVM. */
class FakeProductRepository(initial: List<Product> = emptyList()) : ProductRepository {

    private val productsFlow = MutableStateFlow(initial)
    private val historyFlow = MutableStateFlow<List<PriceChange>>(emptyList())
    private var nextId = (initial.maxOfOrNull { it.id } ?: 0L) + 1

    val insertedBatches = mutableListOf<List<Product>>()
    val updateBatches = mutableListOf<List<ImportedProductUpdate>>()
    val lastUpdateAt = mutableListOf<Long?>()

    val products: List<Product> get() = productsFlow.value

    override fun observeProducts(): Flow<List<Product>> = productsFlow

    override suspend fun getByCode(code: String): Product? =
        productsFlow.value.firstOrNull { it.code == code.trim() }

    override suspend fun getById(id: Long): Product? =
        productsFlow.value.firstOrNull { it.id == id }

    override suspend fun getExistingByCodes(codes: List<String>): Map<String, ExistingProduct> =
        productsFlow.value
            .filter { it.code in codes }
            .associate { it.code to ExistingProduct(id = it.id, code = it.code, status = it.status) }

    override suspend fun register(
        code: String,
        description: String,
        basePriceCents: Long,
        origin: Origin,
        entryAt: Long,
        costCents: Long
    ): Result<Product> {
        if (productsFlow.value.any { it.code == code }) {
            return Result.failure(IllegalStateException("Código duplicado"))
        }
        val product = Product(
            id = nextId++,
            code = code,
            description = description,
            basePriceCents = basePriceCents,
            costCents = costCents,
            origin = origin,
            status = ProductStatus.AVAILABLE,
            entryAt = entryAt
        )
        productsFlow.value = productsFlow.value + product
        return Result.success(product)
    }

    override suspend fun update(
        actor: User,
        productId: Long,
        description: String,
        basePriceCents: Long,
        origin: Origin,
        updatedAt: Long,
        costCents: Long
    ): Result<Unit> {
        val existing = productsFlow.value.firstOrNull { it.id == productId }
            ?: return Result.failure(IllegalStateException("No existe"))
        productsFlow.value = productsFlow.value.map {
            if (it.id == productId) {
                it.copy(
                    description = description,
                    basePriceCents = basePriceCents,
                    origin = origin,
                    costCents = costCents
                )
            } else {
                it
            }
        }
        return Result.success(Unit)
    }

    override suspend fun delete(actor: User, productId: Long): Result<Unit> {
        val existing = productsFlow.value.firstOrNull { it.id == productId }
            ?: return Result.failure(IllegalStateException("No existe"))
        if (existing.status == ProductStatus.SOLD) {
            return Result.failure(IllegalStateException("Vendida"))
        }
        productsFlow.value = productsFlow.value.filterNot { it.id == productId }
        return Result.success(Unit)
    }

    override suspend fun insertImported(products: List<Product>): Int {
        insertedBatches += products
        val existingCodes = productsFlow.value.map { it.code }.toMutableSet()
        val toInsert = products.filter { existingCodes.add(it.code) }.map { it.copy(id = nextId++) }
        productsFlow.value = productsFlow.value + toInsert
        return toInsert.size
    }

    override suspend fun updateImported(items: List<ImportedProductUpdate>, updatedAt: Long): Int {
        updateBatches += items
        lastUpdateAt += updatedAt
        var updated = 0
        val byId = items.associateBy { it.id }
        productsFlow.value = productsFlow.value.map { product ->
            val change = byId[product.id]
            if (change != null && product.status == ProductStatus.AVAILABLE) {
                updated++
                product.copy(
                    description = change.description,
                    basePriceCents = change.basePriceCents,
                    origin = change.origin
                )
            } else {
                product
            }
        }
        return updated
    }

    override fun observePriceChanges(): Flow<List<PriceChange>> = historyFlow

    override suspend fun getAllPriceChanges(): List<PriceChange> = historyFlow.value
}

/** Repositorio de ventas en memoria para pruebas JVM. */
class FakeSaleRepository(
    initialSales: List<Sale> = emptyList(),
    initialItems: List<SaleItem> = emptyList()
) : SaleRepository {

    private val salesFlow = MutableStateFlow(initialSales)
    private val itemsFlow = MutableStateFlow(initialItems)

    var nextConfirmResult: ConfirmSaleResult = ConfirmSaleResult.Error("No configurado")
    var confirmCalls = 0
        private set
    var lastSeller: User? = null
        private set
    var lastItems: List<SaleDraftItem> = emptyList()
        private set
    var lastCashReceivedCents: Long? = null
        private set
    var lastPaymentMethod: PaymentMethod? = null
        private set
    var voidCalls = 0
        private set
    var lastVoidReason: String? = null
        private set

    override fun observeSales(): Flow<List<Sale>> = salesFlow

    override fun observeSaleItems(): Flow<List<SaleItem>> = itemsFlow

    override suspend fun getAllSales(): List<Sale> = salesFlow.value

    override suspend fun getAllSaleItems(): List<SaleItem> = itemsFlow.value

    override suspend fun getSaleItems(saleId: Long): List<SaleItem> =
        itemsFlow.value.filter { it.saleId == saleId }

    override suspend fun getSaleById(saleId: Long): Sale? =
        salesFlow.value.firstOrNull { it.id == saleId }

    override suspend fun getLastItemForProduct(productId: Long): SaleItem? =
        itemsFlow.value.lastOrNull { it.productId == productId }

    override suspend fun confirmSale(
        seller: User,
        items: List<SaleDraftItem>,
        paymentMethod: PaymentMethod,
        cashReceivedCents: Long,
        now: Long
    ): ConfirmSaleResult {
        confirmCalls++
        lastSeller = seller
        lastItems = items
        lastPaymentMethod = paymentMethod
        lastCashReceivedCents = cashReceivedCents
        val result = nextConfirmResult
        if (result is ConfirmSaleResult.Success) {
            salesFlow.value = salesFlow.value + result.sale
        }
        return result
    }

    override suspend fun voidSale(
        actor: User,
        saleId: Long,
        reason: String,
        now: Long
    ): Result<Sale> {
        voidCalls++
        lastVoidReason = reason
        val existing = salesFlow.value.firstOrNull { it.id == saleId }
            ?: return Result.failure(IllegalStateException("La venta #$saleId ya no existe."))
        val voided = existing.copy(
            status = SaleStatus.VOIDED,
            voidedAt = now,
            voidedByName = actor.displayName,
            voidReason = reason.trim()
        )
        salesFlow.value = salesFlow.value.map { if (it.id == saleId) voided else it }
        return Result.success(voided)
    }
}
