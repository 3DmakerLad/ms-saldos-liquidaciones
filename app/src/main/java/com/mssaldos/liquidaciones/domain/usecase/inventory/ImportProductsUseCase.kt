package com.mssaldos.liquidaciones.domain.usecase.inventory

import com.mssaldos.liquidaciones.domain.model.ImportPreview
import com.mssaldos.liquidaciones.domain.model.ImportSummary
import com.mssaldos.liquidaciones.domain.model.ImportedProductUpdate
import com.mssaldos.liquidaciones.domain.model.Product
import com.mssaldos.liquidaciones.domain.model.ProductStatus
import com.mssaldos.liquidaciones.domain.repository.ProductRepository
import java.time.Clock
import javax.inject.Inject

/**
 * Aplica una vista previa de importación:
 *  - Inserta las filas nuevas como Disponibles.
 *  - Si [updateExisting] es true, actualiza descripción/precio/origen de las existentes que sigan
 *    Disponibles (las vendidas nunca se tocan).
 *  - Las filas con error no se importan.
 */
class ImportProductsUseCase @Inject constructor(
    private val productRepository: ProductRepository,
    private val clock: Clock
) {
    suspend operator fun invoke(preview: ImportPreview, updateExisting: Boolean): ImportSummary {
        val now = clock.millis()

        val newProducts = preview.toInsert.map { row ->
            Product(
                id = 0,
                code = row.code,
                description = row.description,
                basePriceCents = row.basePriceCents ?: 0L,
                origin = row.origin ?: error("Fila validada sin origen"),
                status = ProductStatus.AVAILABLE,
                entryAt = now
            )
        }
        val inserted = if (newProducts.isEmpty()) 0 else productRepository.insertImported(newProducts)

        val updates = if (updateExisting) {
            preview.toUpdate.map { row ->
                ImportedProductUpdate(
                    id = row.existingProductId ?: error("Fila duplicada sin id existente"),
                    description = row.description,
                    basePriceCents = row.basePriceCents ?: 0L,
                    origin = row.origin ?: error("Fila validada sin origen")
                )
            }
        } else {
            emptyList()
        }
        val updated = if (updates.isEmpty()) 0 else productRepository.updateImported(updates, now)

        return ImportSummary(
            inserted = inserted,
            updated = updated,
            skippedSold = preview.existingSoldRows.size,
            skippedExisting = if (updateExisting) 0 else preview.existingAvailableRows.size,
            invalid = preview.invalidRows.size
        )
    }
}
