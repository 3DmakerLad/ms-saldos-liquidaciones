package com.mssaldos.liquidaciones.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.mssaldos.liquidaciones.data.local.entity.ProductEntity
import com.mssaldos.liquidaciones.domain.model.Origin
import kotlinx.coroutines.flow.Flow

@Dao
interface ProductDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(product: ProductEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(products: List<ProductEntity>)

    /** Inserción usada por el importador: omite (devuelve -1) los códigos que ya existen. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAllIgnore(products: List<ProductEntity>): List<Long>

    @Update
    suspend fun update(product: ProductEntity)

    /** Actualiza una prenda importada solo si sigue Disponible. Devuelve filas afectadas (0 o 1). */
    @Query(
        "UPDATE products SET description = :description, basePriceCents = :basePriceCents, " +
            "origin = :origin, updatedAt = :updatedAt WHERE id = :id AND status = 'AVAILABLE'"
    )
    suspend fun updateImported(
        id: Long,
        description: String,
        basePriceCents: Long,
        origin: Origin,
        updatedAt: Long
    ): Int

    @Query("SELECT * FROM products WHERE code IN (:codes)")
    suspend fun findByCodes(codes: List<String>): List<ProductEntity>

    @Delete
    suspend fun delete(product: ProductEntity)

    @Query("SELECT * FROM products ORDER BY entryAt DESC, id DESC")
    fun observeAll(): Flow<List<ProductEntity>>

    @Query("SELECT * FROM products ORDER BY entryAt DESC, id DESC")
    suspend fun getAll(): List<ProductEntity>

    @Query("SELECT * FROM products WHERE code = :code LIMIT 1")
    suspend fun findByCode(code: String): ProductEntity?

    @Query("SELECT * FROM products WHERE id = :id LIMIT 1")
    suspend fun findById(id: Long): ProductEntity?

    @Query("SELECT COUNT(*) FROM products")
    suspend fun count(): Int

    @Query("SELECT COUNT(*) FROM products WHERE status = 'AVAILABLE'")
    fun observeAvailableCount(): Flow<Int>

    @Query("SELECT COUNT(*) FROM products WHERE status = 'SOLD'")
    fun observeSoldCount(): Flow<Int>

    @Query("SELECT * FROM products WHERE status = 'AVAILABLE' ORDER BY entryAt DESC, id DESC")
    suspend fun getAvailable(): List<ProductEntity>

    @Query("SELECT * FROM products WHERE saleId = :saleId ORDER BY id ASC")
    suspend fun getBySale(saleId: Long): List<ProductEntity>

    @Query("DELETE FROM products")
    suspend fun deleteAll()
}
