package com.mssaldos.liquidaciones.domain.usecase.inventory

import com.mssaldos.liquidaciones.domain.model.ImportPreview
import com.mssaldos.liquidaciones.domain.model.ImportRow
import com.mssaldos.liquidaciones.domain.model.ImportSummary
import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.ParsedImport
import com.mssaldos.liquidaciones.domain.model.Product
import com.mssaldos.liquidaciones.domain.model.ProductStatus
import com.mssaldos.liquidaciones.domain.model.RawImportRow
import com.mssaldos.liquidaciones.testing.FakeProductRepository
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

class ImportUseCasesTest {

    // ------------------------------------------------------------ BuildImportPreviewUseCase

    private fun existingProducts() = listOf(
        Product(
            id = 10,
            code = "MSA010",
            description = "Polo existente",
            basePriceCents = 1_000,
            origin = Origin.MS_STORE,
            status = ProductStatus.AVAILABLE,
            entryAt = 1L
        ),
        Product(
            id = 11,
            code = "MSA011",
            description = "Casaca ya vendida",
            basePriceCents = 2_500,
            origin = Origin.MS_STORE,
            status = ProductStatus.SOLD,
            entryAt = 1L,
            soldAt = 2L,
            saleId = 1L
        )
    )

    private val rawRows = listOf(
        RawImportRow(2, "NEW1", "Casaca nueva", "35.50", ""),
        RawImportRow(3, "MSA010", "Polo editado", "20", "MS Store"),
        RawImportRow(4, "MSA011", "Casaca vendida", "30", "Redi Store"),
        RawImportRow(5, "NEW1", "Repetida en archivo", "10", "MS Store"),
        RawImportRow(6, "", "", "abc", "Otro"),
        RawImportRow(7, "NEW2", "Pantalón", "0", ""),
        RawImportRow(8, "NEW3", "Falda", "", "")
    )

    @Test
    fun preview_classifiesRowsAndValidatesEachField() = runTest {
        val repository = FakeProductRepository(existingProducts())
        val useCase = BuildImportPreviewUseCase(repository)

        val preview = useCase(
            fileName = "ropa.csv",
            parsed = ParsedImport(rows = rawRows),
            defaultOrigin = Origin.REDI_STORE
        )

        assertEquals("ropa.csv", preview.fileName)
        assertEquals(7, preview.totalRows)

        val byRow = preview.rows.associateBy { it.rowNumber }

        // Fila nueva: usa el origen por defecto cuando viene vacío.
        val newRow = byRow.getValue(2)
        assertTrue(newRow.isNew)
        assertTrue(newRow.isValid)
        assertEquals(3_550L, newRow.basePriceCents)
        assertEquals(Origin.REDI_STORE, newRow.origin)
        assertFalse(newRow.isDuplicate)

        // Código existente disponible: se puede actualizar.
        val existingAvailable = byRow.getValue(3)
        assertTrue(existingAvailable.isValid)
        assertTrue(existingAvailable.isDuplicate)
        assertTrue(existingAvailable.canUpdateExisting)
        assertEquals(ProductStatus.AVAILABLE, existingAvailable.duplicateStatus)
        assertEquals(10L, existingAvailable.existingProductId)
        assertEquals(2_000L, existingAvailable.basePriceCents)
        assertEquals(Origin.MS_STORE, existingAvailable.origin)

        // Código existente vendido: nunca se actualiza.
        val existingSold = byRow.getValue(4)
        assertTrue(existingSold.isValid)
        assertTrue(existingSold.isExisting)
        assertFalse(existingSold.canUpdateExisting)
        assertTrue(existingSold.willSkip)
        assertEquals(ProductStatus.SOLD, existingSold.duplicateStatus)

        // Código repetido dentro del archivo: error.
        val duplicatedInFile = byRow.getValue(5)
        assertFalse(duplicatedInFile.isValid)
        assertTrue(duplicatedInFile.errors.any { it.contains("repetido en el archivo") && it.contains("fila 2") })

        // Fila con varios errores.
        val allWrong = byRow.getValue(6)
        assertFalse(allWrong.isValid)
        assertEquals(
            listOf(
                "Código vacío",
                "Descripción vacía",
                "Precio inválido",
                "Origen no reconocido (usa MS Store o Redi Store)"
            ),
            allWrong.errors
        )

        // Precio cero.
        val zeroPrice = byRow.getValue(7)
        assertFalse(zeroPrice.isValid)
        assertTrue(zeroPrice.errors.contains("El precio debe ser mayor a 0"))
        assertEquals(Origin.REDI_STORE, zeroPrice.origin)

        // Precio vacío.
        val emptyPrice = byRow.getValue(8)
        assertFalse(emptyPrice.isValid)
        assertTrue(emptyPrice.errors.contains("Precio vacío"))

        assertEquals(1, preview.newRows.size)
        assertEquals(1, preview.existingAvailableRows.size)
        assertEquals(1, preview.existingSoldRows.size)
        assertEquals(4, preview.invalidRows.size)
        assertTrue(preview.canImport(updateExisting = false))
        assertTrue(preview.canImport(updateExisting = true))
    }

    @Test
    fun preview_withOnlyExistingRows_onlyCanImportWhenUpdating() = runTest {
        val repository = FakeProductRepository(existingProducts())
        val useCase = BuildImportPreviewUseCase(repository)
        val parsed = ParsedImport(
            rows = listOf(
                RawImportRow(2, "MSA010", "Polo editado", "20", ""),
                RawImportRow(3, "MSA011", "Vendida", "20", "")
            )
        )

        val preview = useCase("archivo.csv", parsed, Origin.MS_STORE)

        assertTrue(preview.newRows.isEmpty())
        assertEquals(1, preview.existingAvailableRows.size)
        assertFalse(preview.canImport(updateExisting = false))
        assertTrue(preview.canImport(updateExisting = true))
    }

    @Test
    fun preview_withNoValidRows_cannotImport() = runTest {
        val repository = FakeProductRepository(existingProducts())
        val useCase = BuildImportPreviewUseCase(repository)
        val parsed = ParsedImport(rows = listOf(RawImportRow(2, "", "", "", "Otro")))

        val preview = useCase("archivo.csv", parsed, Origin.MS_STORE)

        assertFalse(preview.canImport(updateExisting = false))
        assertFalse(preview.canImport(updateExisting = true))
        assertEquals(1, preview.invalidRows.size)
    }

    // ------------------------------------------------------------ ImportProductsUseCase

    private val nowMillis = 1_700_000_000_000L
    private val clock: Clock = Clock.fixed(Instant.ofEpochMilli(nowMillis), ZoneOffset.UTC)

    private fun preview() = ImportPreview(
        fileName = "ropa.xlsx",
        rows = listOf(
            ImportRow(
                rowNumber = 2,
                code = "NEW1",
                description = "Casaca nueva",
                basePriceCents = 3_550,
                origin = Origin.REDI_STORE
            ),
            ImportRow(
                rowNumber = 3,
                code = "MSA010",
                description = "Polo actualizado",
                basePriceCents = 1_500,
                origin = Origin.REDI_STORE,
                isDuplicate = true,
                duplicateStatus = ProductStatus.AVAILABLE,
                existingProductId = 10
            ),
            ImportRow(
                rowNumber = 4,
                code = "MSA011",
                description = "Intento sobre vendida",
                basePriceCents = 9_900,
                origin = Origin.REDI_STORE,
                isDuplicate = true,
                duplicateStatus = ProductStatus.SOLD,
                existingProductId = 11
            ),
            ImportRow(
                rowNumber = 5,
                code = "BAD",
                description = "Precio malo",
                basePriceCents = null,
                origin = Origin.MS_STORE,
                errors = listOf("Precio inválido")
            )
        )
    )

    @Test
    fun import_withoutUpdatingExisting_insertsNewSkipsExistingAndSoldAndInvalid() = runTest {
        val repository = FakeProductRepository(existingProducts())
        val useCase = ImportProductsUseCase(repository, clock)

        val summary = useCase(preview(), updateExisting = false)

        assertEquals(ImportSummary(inserted = 1, updated = 0, skippedSold = 1, skippedExisting = 1, invalid = 1), summary)
        assertEquals(4, summary.totalProcessed)

        assertEquals(1, repository.insertedBatches.size)
        val inserted = repository.insertedBatches.single().single()
        assertEquals("NEW1", inserted.code)
        assertEquals("Casaca nueva", inserted.description)
        assertEquals(3_550L, inserted.basePriceCents)
        assertEquals(Origin.REDI_STORE, inserted.origin)
        assertEquals(ProductStatus.AVAILABLE, inserted.status)
        assertEquals(nowMillis, inserted.entryAt)
        assertTrue(repository.updateBatches.isEmpty())

        val existing = repository.products.first { it.code == "MSA010" }
        assertEquals("Polo existente", existing.description)
        assertEquals(1_000L, existing.basePriceCents)
    }

    @Test
    fun import_updatingExisting_updatesOnlyAvailableAndNeverSold() = runTest {
        val repository = FakeProductRepository(existingProducts())
        val useCase = ImportProductsUseCase(repository, clock)

        val summary = useCase(preview(), updateExisting = true)

        assertEquals(ImportSummary(inserted = 1, updated = 1, skippedSold = 1, skippedExisting = 0, invalid = 1), summary)
        assertEquals(4, summary.totalProcessed)

        val available = repository.products.first { it.code == "MSA010" }
        assertEquals("Polo actualizado", available.description)
        assertEquals(1_500L, available.basePriceCents)
        assertEquals(Origin.REDI_STORE, available.origin)
        assertEquals(ProductStatus.AVAILABLE, available.status)

        val sold = repository.products.first { it.code == "MSA011" }
        assertEquals("Casaca ya vendida", sold.description)
        assertEquals(2_500L, sold.basePriceCents)
        assertEquals(Origin.MS_STORE, sold.origin)
        assertEquals(ProductStatus.SOLD, sold.status)

        assertEquals(1, repository.products.count { it.code == "NEW1" })
        assertNotNull(repository.products.firstOrNull { it.code == "NEW1" })
        assertEquals(listOf(nowMillis), repository.lastUpdateAt)
    }

    @Test
    fun import_withEmptyPreview_doesNothing() = runTest {
        val repository = FakeProductRepository(existingProducts())
        val useCase = ImportProductsUseCase(repository, clock)

        val summary = useCase(ImportPreview("vacio.csv", emptyList()), updateExisting = true)

        assertEquals(ImportSummary(0, 0, 0, 0, 0), summary)
        assertTrue(repository.insertedBatches.isEmpty())
        assertTrue(repository.updateBatches.isEmpty())
    }
}
