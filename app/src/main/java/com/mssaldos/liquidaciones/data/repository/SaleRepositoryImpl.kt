package com.mssaldos.liquidaciones.data.repository

import androidx.room.withTransaction
import com.mssaldos.liquidaciones.data.local.MsDatabase
import com.mssaldos.liquidaciones.data.local.dao.PriceHistoryDao
import com.mssaldos.liquidaciones.data.local.dao.ProductDao
import com.mssaldos.liquidaciones.data.local.dao.SaleDao
import com.mssaldos.liquidaciones.data.local.entity.PriceHistoryEntity
import com.mssaldos.liquidaciones.data.local.entity.SaleEntity
import com.mssaldos.liquidaciones.data.local.entity.SaleItemEntity
import com.mssaldos.liquidaciones.domain.model.PaymentMethod
import com.mssaldos.liquidaciones.domain.model.PriceChangeSource
import com.mssaldos.liquidaciones.domain.model.ProductStatus
import com.mssaldos.liquidaciones.domain.model.Sale
import com.mssaldos.liquidaciones.domain.model.SaleDraftItem
import com.mssaldos.liquidaciones.domain.model.SaleItem
import com.mssaldos.liquidaciones.domain.model.SaleStatus
import com.mssaldos.liquidaciones.domain.model.User
import com.mssaldos.liquidaciones.domain.model.UserRole
import com.mssaldos.liquidaciones.domain.repository.ConfirmSaleResult
import com.mssaldos.liquidaciones.domain.repository.SaleRepository
import com.mssaldos.liquidaciones.domain.usecase.sales.SaleStockPolicy
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Ventas sobre Room. [confirmSale] corre en una transacción:
 *   1. Revalida con [SaleStockPolicy] que cada prenda siga Disponible.
 *   2. Inserta la venta y su detalle (con precio base, precio final, costo y quién ajustó el precio).
 *   3. Marca cada prenda como Vendida (descuenta el stock) con [SaleStockPolicy.applySale].
 * Si algo falla (por ejemplo, una prenda ya fue vendida), la transacción se revierte completa.
 *
 * [voidSale] también corre en una transacción: anula la venta, guarda el motivo y devuelve las
 * prendas de esa venta al stock como Disponibles.
 */
@Singleton
class SaleRepositoryImpl @Inject constructor(
    private val db: MsDatabase,
    private val saleDao: SaleDao,
    private val productDao: ProductDao,
    private val priceHistoryDao: PriceHistoryDao
) : SaleRepository {

    override fun observeSales(): Flow<List<Sale>> =
        saleDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeSaleItems(): Flow<List<SaleItem>> =
        saleDao.observeAllItems().map { list -> list.map { it.toDomain() } }

    override suspend fun getAllSales(): List<Sale> =
        saleDao.getAll().map { it.toDomain() }

    override suspend fun getAllSaleItems(): List<SaleItem> =
        saleDao.getAllItems().map { it.toDomain() }

    override suspend fun getSaleItems(saleId: Long): List<SaleItem> =
        saleDao.getItemsForSale(saleId).map { it.toDomain() }

    override suspend fun getSaleById(saleId: Long): Sale? =
        saleDao.findById(saleId)?.toDomain()

    override suspend fun getLastItemForProduct(productId: Long): SaleItem? =
        saleDao.findLastItemByProduct(productId)?.toDomain()

    override suspend fun confirmSale(
        seller: User,
        items: List<SaleDraftItem>,
        paymentMethod: PaymentMethod,
        cashReceivedCents: Long,
        now: Long
    ): ConfirmSaleResult {
        if (items.isEmpty()) {
            return ConfirmSaleResult.Error("Agrega al menos una prenda a la venta.")
        }
        val totalCents = items.sumOf { it.salePriceCents }
        val isCash = paymentMethod == PaymentMethod.CASH
        if (isCash && cashReceivedCents < totalCents) {
            return ConfirmSaleResult.Error("El efectivo recibido no alcanza para cubrir la venta.")
        }
        val recordedCashReceived = if (isCash) cashReceivedCents else 0L
        val changeCents = if (isCash) cashReceivedCents - totalCents else 0L

        return try {
            val saleId = db.withTransaction {
                // 1. Revalidar stock antes de escribir nada (en el mismo orden que el carrito).
                val currentProducts = items.map { item -> productDao.findById(item.productId) }
                val currentEntities = currentProducts.filterNotNull()
                val currentDomain = currentProducts.map { it?.toDomain() }
                val conflict = SaleStockPolicy.validateAvailability(currentDomain, items)
                if (conflict != null) throw SaleConflictException(conflict)

                // 2. Crear la venta.
                val saleEntity = SaleEntity(
                    createdAt = now,
                    sellerUserId = seller.id,
                    sellerName = seller.displayName,
                    totalCents = totalCents,
                    itemsCount = items.size,
                    cashReceivedCents = recordedCashReceived,
                    changeCents = changeCents,
                    paymentMethod = paymentMethod,
                    status = SaleStatus.COMPLETED
                )
                val newSaleId = saleDao.insertSale(saleEntity)

                // 3. Detalle + descuento de stock.
                val soldProducts = SaleStockPolicy.applySale(
                    productsInCartOrder = currentEntities.map { it.toDomain() },
                    items = items,
                    saleId = newSaleId,
                    now = now
                )
                soldProducts.forEachIndexed { index, sold ->
                    // Se conserva la entidad original (createdAt, entryAt) y solo cambia el stock.
                    productDao.update(
                        currentEntities[index].copy(
                            status = sold.status,
                            soldAt = sold.soldAt,
                            saleId = sold.saleId,
                            updatedAt = now
                        )
                    )
                }

                val itemEntities = items.map { item ->
                    val changed = item.salePriceCents != item.basePriceCents
                    SaleItemEntity(
                        saleId = newSaleId,
                        productId = item.productId,
                        code = item.code,
                        description = item.description,
                        origin = item.origin,
                        basePriceCents = item.basePriceCents,
                        salePriceCents = item.salePriceCents,
                        costCents = item.costCents,
                        priceChanged = changed,
                        priceChangedByUserId = if (changed) item.priceChangedByUserId ?: seller.id else null,
                        priceChangedByName = if (changed) item.priceChangedByName ?: seller.displayName else null
                    )
                }
                saleDao.insertSaleItems(itemEntities)
                // Historial de precios: los ajustes de precio hechos al vender quedan registrados.
                items.filter { it.salePriceCents != it.basePriceCents }.forEach { item ->
                    priceHistoryDao.insert(
                        PriceHistoryEntity(
                            productId = item.productId,
                            code = item.code,
                            description = item.description,
                            oldPriceCents = item.basePriceCents,
                            newPriceCents = item.salePriceCents,
                            source = PriceChangeSource.SALE,
                            changedByUserId = item.priceChangedByUserId ?: seller.id,
                            changedByName = item.priceChangedByName ?: seller.displayName,
                            changedAt = now
                        )
                    )
                }
                newSaleId
            }

            ConfirmSaleResult.Success(
                Sale(
                    id = saleId,
                    createdAt = now,
                    sellerUserId = seller.id,
                    sellerName = seller.displayName,
                    totalCents = totalCents,
                    itemsCount = items.size,
                    cashReceivedCents = recordedCashReceived,
                    changeCents = changeCents,
                    paymentMethod = paymentMethod,
                    status = SaleStatus.COMPLETED
                )
            )
        } catch (e: SaleConflictException) {
            ConfirmSaleResult.Error(e.message ?: "No se pudo confirmar la venta.")
        }
    }

    override suspend fun voidSale(
        actor: User,
        saleId: Long,
        reason: String,
        now: Long
    ): Result<Sale> {
        if (actor.role != UserRole.ADMIN) {
            return Result.failure(SecurityException("Solo el administrador puede anular ventas."))
        }
        val cleanReason = reason.trim()
        if (cleanReason.isEmpty()) {
            return Result.failure(IllegalArgumentException("Escribe el motivo de la anulación."))
        }
        return try {
            val voided = db.withTransaction {
                val sale = saleDao.findById(saleId)
                    ?: throw SaleConflictException("La venta #$saleId ya no existe.")
                if (sale.status == SaleStatus.VOIDED) {
                    throw SaleConflictException("La venta #$saleId ya estaba anulada.")
                }
                val affected = saleDao.markVoided(
                    saleId = saleId,
                    voidedAt = now,
                    voidedByName = actor.displayName,
                    voidReason = cleanReason
                )
                if (affected == 0) {
                    throw SaleConflictException("La venta #$saleId ya estaba anulada.")
                }
                // Reponer al stock las prendas que siguen vendidas en esta venta.
                productDao.getBySale(saleId).forEach { product ->
                    productDao.update(
                        product.copy(
                            status = ProductStatus.AVAILABLE,
                            soldAt = null,
                            saleId = null,
                            updatedAt = now
                        )
                    )
                }
                sale.copy(
                    status = SaleStatus.VOIDED,
                    voidedAt = now,
                    voidedByName = actor.displayName,
                    voidReason = cleanReason
                ).toDomain()
            }
            Result.success(voided)
        } catch (e: SaleConflictException) {
            Result.failure(IllegalStateException(e.message ?: "No se pudo anular la venta."))
        }
    }

    /** Excepción interna para revertir la transacción cuando una prenda ya no está disponible. */
    private class SaleConflictException(message: String) : Exception(message)
}
