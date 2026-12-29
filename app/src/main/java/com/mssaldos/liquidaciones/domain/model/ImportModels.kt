package com.mssaldos.liquidaciones.domain.model

/**
 * Fila cruda leída de un Excel/CSV, tal como viene en el archivo (sin validar todavía).
 * `priceRaw` se deja como texto para convertirla con [Money.parseToCents] al construir la vista previa.
 */
data class RawImportRow(
    val rowNumber: Int,
    val code: String,
    val description: String,
    val priceRaw: String,
    val originRaw: String
)

/** Resultado de leer el archivo: filas crudas o un error que impide continuar. */
data class ParsedImport(
    val rows: List<RawImportRow> = emptyList(),
    val fatalError: String? = null
) {
    val isValid: Boolean get() = fatalError == null
}

/** Datos mínimos de una prenda que ya existe en el inventario (para detectar duplicados al importar). */
data class ExistingProduct(
    val id: Long,
    val code: String,
    val status: ProductStatus
)

/**
 * Fila ya evaluada para la vista previa de importación.
 * `errors` vacío = fila válida. `isDuplicate` = el código ya existe en el inventario.
 */
data class ImportRow(
    val rowNumber: Int,
    val code: String,
    val description: String,
    val basePriceCents: Long?,
    val origin: Origin?,
    val errors: List<String> = emptyList(),
    val isDuplicate: Boolean = false,
    val duplicateStatus: ProductStatus? = null,
    val existingProductId: Long? = null
) {
    val isValid: Boolean get() = errors.isEmpty()
    val isNew: Boolean get() = isValid && !isDuplicate
    val isExisting: Boolean get() = isValid && isDuplicate
    val canUpdateExisting: Boolean get() = isExisting && duplicateStatus == ProductStatus.AVAILABLE
    val willSkip: Boolean get() = isExisting && duplicateStatus == ProductStatus.SOLD
}

/** Vista previa completa de un archivo antes de importar. */
data class ImportPreview(
    val fileName: String,
    val rows: List<ImportRow>
) {
    val totalRows: Int get() = rows.size
    val newRows: List<ImportRow> get() = rows.filter { it.isNew }
    val existingAvailableRows: List<ImportRow> get() = rows.filter { it.canUpdateExisting }
    val existingSoldRows: List<ImportRow> get() = rows.filter { it.willSkip }
    val invalidRows: List<ImportRow> get() = rows.filter { !it.isValid }

    /** Filas que se insertarán como prendas nuevas. */
    val toInsert: List<ImportRow> get() = newRows

    /** Filas existentes (disponibles) que se actualizarán si el usuario activa "actualizar existentes". */
    val toUpdate: List<ImportRow> get() = existingAvailableRows

    fun canImport(updateExisting: Boolean): Boolean =
        newRows.isNotEmpty() || (updateExisting && existingAvailableRows.isNotEmpty())
}

/** Resumen después de aplicar la importación. */
data class ImportSummary(
    val inserted: Int,
    val updated: Int,
    val skippedSold: Int,
    val skippedExisting: Int,
    val invalid: Int
) {
    val totalProcessed: Int get() = inserted + updated + skippedSold + skippedExisting + invalid
}

/** Datos para actualizar una prenda existente durante la importación. */
data class ImportedProductUpdate(
    val id: Long,
    val description: String,
    val basePriceCents: Long,
    val origin: Origin
)
