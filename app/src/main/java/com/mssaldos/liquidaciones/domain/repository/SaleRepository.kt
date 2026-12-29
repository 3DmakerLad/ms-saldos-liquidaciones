package com.mssaldos.liquidaciones.domain.repository

import com.mssaldos.liquidaciones.domain.model.Sale
import com.mssaldos.liquidaciones.domain.model.SaleDraftItem
import com.mssaldos.liquidaciones.domain.model.SaleItem
import com.mssaldos.liquidaciones.domain.model.User
import kotlinx.coroutines.flow.Flow

/** Resultado de confirmar una venta. */
sealed interface ConfirmSaleResult {
    data class Success(val sale: Sale) : ConfirmSaleResult
    data class Error(val message: String) : ConfirmSaleResult
}

/** Ventas y su detalle. Confirmar una venta descuenta el stock en una sola transacción. */
interface SaleRepository {

    fun observeSales(): Flow<List<Sale>>

    fun observeSaleItems(): Flow<List<SaleItem>>

    suspend fun getAllSales(): List<Sale>

    suspend fun getAllSaleItems(): List<SaleItem>

    suspend fun getSaleItems(saleId: Long): List<SaleItem>

    suspend fun getSaleById(saleId: Long): Sale?

    suspend fun getLastItemForProduct(productId: Long): SaleItem?

    /**
     * Confirma la venta: revalida que cada prenda siga Disponible, crea la venta y sus ítems,
     * y marca las prendas como Vendidas. Todo ocurre en una transacción Room.
     */
    suspend fun confirmSale(
        seller: User,
        items: List<SaleDraftItem>,
        cashReceivedCents: Long,
        now: Long
    ): ConfirmSaleResult
}
