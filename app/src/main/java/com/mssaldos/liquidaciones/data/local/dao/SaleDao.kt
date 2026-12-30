package com.mssaldos.liquidaciones.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.mssaldos.liquidaciones.data.local.entity.SaleEntity
import com.mssaldos.liquidaciones.data.local.entity.SaleItemEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface SaleDao {
    @Insert
    suspend fun insertSale(sale: SaleEntity): Long

    @Insert
    suspend fun insertSaleItems(items: List<SaleItemEntity>)

    /** Restauración de respaldo: conserva los ids originales. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllSales(sales: List<SaleEntity>)

    @Query("SELECT * FROM sales ORDER BY createdAt DESC, id DESC")
    fun observeAll(): Flow<List<SaleEntity>>

    @Query("SELECT * FROM sales ORDER BY createdAt DESC, id DESC")
    suspend fun getAll(): List<SaleEntity>

    @Query("SELECT * FROM sales WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): SaleEntity?

    @Query("SELECT * FROM sale_items WHERE saleId = :saleId ORDER BY id ASC")
    suspend fun getItemsForSale(saleId: Long): List<SaleItemEntity>

    @Query("SELECT * FROM sale_items ORDER BY id ASC")
    suspend fun getAllItems(): List<SaleItemEntity>

    @Query("SELECT * FROM sale_items ORDER BY id ASC")
    fun observeAllItems(): Flow<List<SaleItemEntity>>

    @Query("SELECT * FROM sale_items WHERE productId = :productId ORDER BY id DESC LIMIT 1")
    suspend fun findLastItemByProduct(productId: Long): SaleItemEntity?

    @Query("SELECT COALESCE(SUM(totalCents), 0) FROM sales WHERE createdAt >= :from AND createdAt < :to")
    suspend fun sumTotalBetween(from: Long, to: Long): Long

    @Query("SELECT COUNT(*) FROM sales WHERE createdAt >= :from AND createdAt < :to")
    suspend fun countBetween(from: Long, to: Long): Int

    @Query("SELECT * FROM sales WHERE createdAt >= :from AND createdAt < :to ORDER BY createdAt DESC, id DESC")
    suspend fun getBetween(from: Long, to: Long): List<SaleEntity>

    @Query("SELECT COALESCE(SUM(totalCents), 0) FROM sales")
    fun observeTotalSalesCents(): Flow<Long>

    /** Anula una venta completada y registra quién lo hizo, cuándo y por qué. Devuelve filas afectadas. */
    @Query(
        "UPDATE sales SET status = 'VOIDED', voidedAt = :voidedAt, voidedByName = :voidedByName, " +
            "voidReason = :voidReason WHERE id = :saleId AND status = 'COMPLETED'"
    )
    suspend fun markVoided(
        saleId: Long,
        voidedAt: Long,
        voidedByName: String,
        voidReason: String
    ): Int

    @Query("DELETE FROM sale_items")
    suspend fun deleteAllItems()

    @Query("DELETE FROM sales")
    suspend fun deleteAllSales()
}
