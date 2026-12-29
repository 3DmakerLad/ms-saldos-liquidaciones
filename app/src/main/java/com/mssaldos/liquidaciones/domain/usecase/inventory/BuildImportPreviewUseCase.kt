package com.mssaldos.liquidaciones.domain.usecase.inventory

import com.mssaldos.liquidaciones.domain.model.ImportPreview
import com.mssaldos.liquidaciones.domain.model.ImportRow
import com.mssaldos.liquidaciones.domain.model.Money
import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.ParsedImport
import com.mssaldos.liquidaciones.domain.repository.ProductRepository
import javax.inject.Inject

/**
 * Convierte las filas crudas del Excel/CSV en una vista previa validada:
 *  - Valida código, descripción, precio y origen.
 *  - Marca códigos repetidos dentro del mismo archivo.
 *  - Marca si el código ya existe en el inventario (y si está Disponible o Vendida).
 *
 * Si una fila no trae origen, se usa [defaultOrigin] (el origen elegido en la pantalla de importación).
 * Si trae un origen que no se reconoce, la fila queda como error.
 */
class BuildImportPreviewUseCase @Inject constructor(
    private val productRepository: ProductRepository
) {
    suspend operator fun invoke(
        fileName: String,
        parsed: ParsedImport,
        defaultOrigin: Origin
    ): ImportPreview {
        val codes = parsed.rows.map { it.code.trim() }.filter { it.isNotEmpty() }.distinct()
        val existing = productRepository.getExistingByCodes(codes)
        val firstRowByCode = mutableMapOf<String, Int>()

        val rows = parsed.rows.map { raw ->
            val code = raw.code.trim()
            val description = raw.description.trim()
            val errors = mutableListOf<String>()

            if (code.isEmpty()) errors += "Código vacío"
            if (description.isEmpty()) errors += "Descripción vacía"

            val priceRaw = raw.priceRaw.trim()
            val basePriceCents = Money.parseToCents(priceRaw)
            when {
                priceRaw.isEmpty() -> errors += "Precio vacío"
                basePriceCents == null -> errors += "Precio inválido"
                basePriceCents <= 0 -> errors += "El precio debe ser mayor a 0"
            }

            val origin: Origin? = if (raw.originRaw.isBlank()) {
                defaultOrigin
            } else {
                Origin.fromLabel(raw.originRaw).also {
                    if (it == null) errors += "Origen no reconocido (usa MS Store o Redi Store)"
                }
            }

            if (code.isNotEmpty()) {
                val firstRow = firstRowByCode[code]
                if (firstRow != null) {
                    errors += "Código repetido en el archivo (ya aparece en la fila $firstRow)"
                } else {
                    firstRowByCode[code] = raw.rowNumber
                }
            }

            val existingProduct = existing[code]
            ImportRow(
                rowNumber = raw.rowNumber,
                code = code,
                description = description,
                basePriceCents = basePriceCents,
                origin = origin,
                errors = errors,
                isDuplicate = existingProduct != null,
                duplicateStatus = existingProduct?.status,
                existingProductId = existingProduct?.id
            )
        }

        return ImportPreview(fileName = fileName, rows = rows)
    }
}
