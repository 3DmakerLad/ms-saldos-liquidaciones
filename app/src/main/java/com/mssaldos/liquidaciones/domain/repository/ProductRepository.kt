package com.mssaldos.liquidaciones.domain.repository

import com.mssaldos.liquidaciones.domain.model.ExistingProduct
import com.mssaldos.liquidaciones.domain.model.ImportedProductUpdate
import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.PriceChange
import com.mssaldos.liquidaciones.domain.model.Product
import com.mssaldos.liquidaciones.domain.model.User
import kotlinx.coroutines.flow.Flow

/** Inventario de prendas: cada código de barras es una unidad individual. */
interface ProductRepository {

    fun observeProducts(): Flow<List<Product>>

    suspend fun getByCode(code: String): Product?

    suspend fun getById(id: Long): Product?

    /** Busca qué códigos ya existen (para el importador y el verificador). */
    suspend fun getExistingByCodes(codes: List<String>): Map<String, ExistingProduct>

    /**
     * Registra una prenda nueva como Disponible. Falla si el código ya existe.
     * [costCents] es el costo de compra opcional (0 = no registrado).
     */
    suspend fun register(
        code: String,
        description: String,
        basePriceCents: Long,
        origin: Origin,
        entryAt: Long,
        costCents: Long = 0L
    ): Result<Product>

    /**
     * Solo administrador. Edita descripción, precio base, costo y origen de una prenda Disponible.
     * [costCents] = 0 borra el costo registrado.
     */
    suspend fun update(
        actor: User,
        productId: Long,
        description: String,
        basePriceCents: Long,
        origin: Origin,
        updatedAt: Long,
        costCents: Long = 0L
    ): Result<Unit>

    /** Solo administrador. Elimina una prenda que no haya sido vendida. */
    suspend fun delete(actor: User, productId: Long): Result<Unit>

    /** Inserta prendas de una importación omitiendo códigos que ya existan. Devuelve cuántas insertó. */
    suspend fun insertImported(products: List<Product>): Int

    /** Actualiza prendas existentes que sigan Disponibles. Devuelve cuántas actualizó. */
    suspend fun updateImported(items: List<ImportedProductUpdate>, updatedAt: Long): Int

    /** Historial de cambios de precio/costo de todas las prendas, del más reciente al más antiguo. */
    fun observePriceChanges(): Flow<List<PriceChange>>

    suspend fun getAllPriceChanges(): List<PriceChange>
}
