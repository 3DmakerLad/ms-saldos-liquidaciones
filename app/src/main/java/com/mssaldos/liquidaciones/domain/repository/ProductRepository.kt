package com.mssaldos.liquidaciones.domain.repository

import com.mssaldos.liquidaciones.domain.model.ExistingProduct
import com.mssaldos.liquidaciones.domain.model.ImportedProductUpdate
import com.mssaldos.liquidaciones.domain.model.Origin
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

    /** Registra una prenda nueva como Disponible. Falla si el código ya existe. */
    suspend fun register(
        code: String,
        description: String,
        basePriceCents: Long,
        origin: Origin,
        entryAt: Long
    ): Result<Product>

    /** Solo administrador. Edita descripción, precio base y origen de una prenda Disponible. */
    suspend fun update(
        actor: User,
        productId: Long,
        description: String,
        basePriceCents: Long,
        origin: Origin,
        updatedAt: Long
    ): Result<Unit>

    /** Solo administrador. Elimina una prenda que no haya sido vendida. */
    suspend fun delete(actor: User, productId: Long): Result<Unit>

    /** Inserta prendas de una importación omitiendo códigos que ya existan. Devuelve cuántas insertó. */
    suspend fun insertImported(products: List<Product>): Int

    /** Actualiza prendas existentes que sigan Disponibles. Devuelve cuántas actualizó. */
    suspend fun updateImported(items: List<ImportedProductUpdate>, updatedAt: Long): Int
}
