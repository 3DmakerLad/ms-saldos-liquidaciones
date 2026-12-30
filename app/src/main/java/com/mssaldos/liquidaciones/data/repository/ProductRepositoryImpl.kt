package com.mssaldos.liquidaciones.data.repository

import android.database.sqlite.SQLiteConstraintException
import com.mssaldos.liquidaciones.data.local.dao.PriceHistoryDao
import com.mssaldos.liquidaciones.data.local.dao.ProductDao
import com.mssaldos.liquidaciones.data.local.entity.PriceHistoryEntity
import com.mssaldos.liquidaciones.data.local.entity.ProductEntity
import com.mssaldos.liquidaciones.domain.model.ExistingProduct
import com.mssaldos.liquidaciones.domain.model.ImportedProductUpdate
import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.PriceChange
import com.mssaldos.liquidaciones.domain.model.PriceChangeSource
import com.mssaldos.liquidaciones.domain.model.Product
import com.mssaldos.liquidaciones.domain.model.ProductStatus
import com.mssaldos.liquidaciones.domain.model.User
import com.mssaldos.liquidaciones.domain.model.UserRole
import com.mssaldos.liquidaciones.domain.repository.ProductRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Implementación de inventario sobre Room. Un código de barras = una prenda individual. */
@Singleton
class ProductRepositoryImpl @Inject constructor(
    private val productDao: ProductDao,
    private val priceHistoryDao: PriceHistoryDao
) : ProductRepository {

    override fun observeProducts(): Flow<List<Product>> =
        productDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getByCode(code: String): Product? =
        productDao.findByCode(code.trim())?.toDomain()

    override suspend fun getById(id: Long): Product? =
        productDao.findById(id)?.toDomain()

    override suspend fun getExistingByCodes(codes: List<String>): Map<String, ExistingProduct> {
        if (codes.isEmpty()) return emptyMap()
        // SQLite limita el número de parámetros por consulta; se consulta en bloques.
        return codes.distinct()
            .chunked(MAX_SQL_VARIABLES)
            .flatMap { chunk -> productDao.findByCodes(chunk) }
            .associate { entity ->
                entity.code to ExistingProduct(id = entity.id, code = entity.code, status = entity.status)
            }
    }

    override suspend fun register(
        code: String,
        description: String,
        basePriceCents: Long,
        origin: Origin,
        entryAt: Long,
        costCents: Long
    ): Result<Product> {
        val cleanCode = code.trim()
        val cleanDescription = description.trim()
        if (cleanCode.isEmpty()) return Result.failure(IllegalArgumentException("El código es obligatorio."))
        if (cleanDescription.isEmpty()) return Result.failure(IllegalArgumentException("La descripción es obligatoria."))
        if (basePriceCents <= 0) return Result.failure(IllegalArgumentException("El precio base debe ser mayor a 0."))
        if (costCents < 0) return Result.failure(IllegalArgumentException("El costo no puede ser negativo."))
        if (productDao.findByCode(cleanCode) != null) {
            return Result.failure(duplicateCode(cleanCode))
        }

        val entity = ProductEntity(
            code = cleanCode,
            description = cleanDescription,
            basePriceCents = basePriceCents,
            costCents = costCents,
            origin = origin,
            status = ProductStatus.AVAILABLE,
            entryAt = entryAt,
            createdAt = entryAt,
            updatedAt = entryAt
        )
        return try {
            val id = productDao.insert(entity)
            Result.success(entity.copy(id = id).toDomain())
        } catch (e: SQLiteConstraintException) {
            Result.failure(duplicateCode(cleanCode))
        }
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
        requireAdmin<Unit>(actor, "editar prendas")?.let { return it }

        val existing = productDao.findById(productId)
            ?: return Result.failure(IllegalStateException("La prenda ya no existe en el inventario."))
        if (existing.status == ProductStatus.SOLD) {
            return Result.failure(IllegalStateException("Una prenda vendida no se puede editar."))
        }
        val cleanDescription = description.trim()
        if (cleanDescription.isEmpty()) return Result.failure(IllegalArgumentException("La descripción es obligatoria."))
        if (basePriceCents <= 0) return Result.failure(IllegalArgumentException("El precio base debe ser mayor a 0."))
        if (costCents < 0) return Result.failure(IllegalArgumentException("El costo no puede ser negativo."))

        productDao.update(
            existing.copy(
                description = cleanDescription,
                basePriceCents = basePriceCents,
                costCents = costCents,
                origin = origin,
                updatedAt = updatedAt
            )
        )
        // Historial de precios: se registra cada cambio de precio base o de costo.
        if (existing.basePriceCents != basePriceCents) {
            priceHistoryDao.insert(
                PriceHistoryEntity(
                    productId = existing.id,
                    code = existing.code,
                    description = cleanDescription,
                    oldPriceCents = existing.basePriceCents,
                    newPriceCents = basePriceCents,
                    source = PriceChangeSource.EDIT,
                    changedByUserId = actor.id,
                    changedByName = actor.displayName,
                    changedAt = updatedAt
                )
            )
        }
        if (existing.costCents != costCents) {
            priceHistoryDao.insert(
                PriceHistoryEntity(
                    productId = existing.id,
                    code = existing.code,
                    description = cleanDescription,
                    oldPriceCents = existing.costCents,
                    newPriceCents = costCents,
                    source = PriceChangeSource.COST,
                    changedByUserId = actor.id,
                    changedByName = actor.displayName,
                    changedAt = updatedAt
                )
            )
        }
        return Result.success(Unit)
    }

    override fun observePriceChanges(): Flow<List<PriceChange>> =
        priceHistoryDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getAllPriceChanges(): List<PriceChange> =
        priceHistoryDao.getAll().map { it.toDomain() }

    override suspend fun delete(actor: User, productId: Long): Result<Unit> {
        requireAdmin<Unit>(actor, "eliminar prendas")?.let { return it }

        val existing = productDao.findById(productId)
            ?: return Result.failure(IllegalStateException("La prenda ya no existe en el inventario."))
        if (existing.status == ProductStatus.SOLD) {
            return Result.failure(IllegalStateException("No se puede eliminar una prenda ya vendida; el historial de ventas la conserva."))
        }
        productDao.delete(existing)
        return Result.success(Unit)
    }

    override suspend fun insertImported(products: List<Product>): Int {
        if (products.isEmpty()) return 0
        val entities = products.map { product ->
            ProductEntity(
                code = product.code,
                description = product.description,
                basePriceCents = product.basePriceCents,
                costCents = product.costCents,
                origin = product.origin,
                status = ProductStatus.AVAILABLE,
                entryAt = product.entryAt,
                createdAt = product.entryAt,
                updatedAt = product.entryAt
            )
        }
        return productDao.insertAllIgnore(entities).count { it != -1L }
    }

    override suspend fun updateImported(items: List<ImportedProductUpdate>, updatedAt: Long): Int {
        if (items.isEmpty()) return 0
        return items.sumOf { item ->
            productDao.updateImported(
                id = item.id,
                description = item.description,
                basePriceCents = item.basePriceCents,
                origin = item.origin,
                updatedAt = updatedAt
            )
        }
    }

    private fun duplicateCode(code: String) = IllegalStateException("Ya existe una prenda registrada con el código \"$code\".")

    private fun <T> requireAdmin(actor: User, action: String): Result<T>? =
        if (actor.role == UserRole.ADMIN) {
            null
        } else {
            Result.failure(SecurityException("Solo el administrador puede $action."))
        }

    companion object {
        private const val MAX_SQL_VARIABLES = 500
    }
}
