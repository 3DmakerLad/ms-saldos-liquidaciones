package com.mssaldos.liquidaciones.data.backup

import com.mssaldos.liquidaciones.data.local.entity.ProductEntity
import com.mssaldos.liquidaciones.data.local.entity.SaleEntity
import com.mssaldos.liquidaciones.data.local.entity.SaleItemEntity
import com.mssaldos.liquidaciones.data.local.entity.UserEntity
import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.ProductStatus
import com.mssaldos.liquidaciones.domain.model.UserRole
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Pruebas del respaldo JSON legible: ida y vuelta y rechazo de archivos inválidos. */
class BackupCodecTest {

    private val payload = BackupPayload(
        exportedAtMillis = 1_700_000_000_000L,
        cashFundCents = 15_000L,
        users = listOf(
            UserEntity(
                id = 1,
                username = "admin",
                displayName = "Administrador",
                role = UserRole.ADMIN,
                passwordHash = "hash-admin",
                salt = "salt-admin",
                isActive = true,
                createdAt = 100L
            ),
            UserEntity(
                id = 2,
                username = "empleado",
                displayName = "Empleado",
                role = UserRole.EMPLOYEE,
                passwordHash = "hash-empleado",
                salt = "salt-empleado",
                isActive = false,
                createdAt = 200L
            )
        ),
        products = listOf(
            ProductEntity(
                id = 10,
                code = "MSA001",
                description = "Casaca jean azul M",
                basePriceCents = 3_500,
                origin = Origin.MS_STORE,
                status = ProductStatus.AVAILABLE,
                entryAt = 1_000L,
                createdAt = 1_000L,
                updatedAt = 1_000L
            ),
            ProductEntity(
                id = 11,
                code = "REDI-77",
                description = "Polo negro L",
                basePriceCents = 2_000,
                origin = Origin.REDI_STORE,
                status = ProductStatus.SOLD,
                entryAt = 900L,
                createdAt = 900L,
                updatedAt = 5_000L,
                soldAt = 5_000L,
                saleId = 7L
            )
        ),
        sales = listOf(
            SaleEntity(
                id = 7,
                createdAt = 5_000L,
                sellerUserId = 2,
                sellerName = "Empleado",
                totalCents = 1_750,
                itemsCount = 1,
                cashReceivedCents = 2_000,
                changeCents = 250
            )
        ),
        saleItems = listOf(
            SaleItemEntity(
                id = 20,
                saleId = 7,
                productId = 11,
                code = "REDI-77",
                description = "Polo negro L",
                origin = Origin.REDI_STORE,
                basePriceCents = 2_000,
                salePriceCents = 1_750,
                priceChanged = true,
                priceChangedByUserId = 2,
                priceChangedByName = "Empleado"
            )
        )
    )

    @Test
    fun encode_thenDecode_restoresEveryField() {
        val json = BackupCodec.encode(payload)
        val decoded = BackupCodec.decode(json)

        assertEquals(payload, decoded)
        assertEquals(15_000L, decoded.cashFundCents)
    }

    @Test
    fun encode_isReadableJsonWithMetadataAndNoPlainPasswords() {
        val text = BackupCodec.encode(payload)
        val root = JSONObject(text)

        assertEquals("ms-saldos-liquidaciones", root.getString("app"))
        assertEquals(1, root.getInt("schemaVersion"))
        assertEquals(1_700_000_000_000L, root.getLong("exportedAtMillis"))
        assertEquals(15_000L, root.getLong("cashFundCents"))
        assertEquals(2, root.getJSONArray("users").length())
        assertEquals(2, root.getJSONArray("products").length())
        assertEquals(1, root.getJSONArray("sales").length())
        assertEquals(1, root.getJSONArray("saleItems").length())

        // El JSON es legible (indentado) y los campos nulos quedan como null.
        assertTrue(text.contains("\n"))
        assertTrue(text.contains("\"passwordHash\": \"hash-admin\""))
        assertFalse(text.contains("admin123"))
        assertTrue(JSONObject(text).getJSONArray("products").getJSONObject(0).isNull("soldAt"))
        assertTrue(JSONObject(text).getJSONArray("saleItems").getJSONObject(0).getBoolean("priceChanged"))
    }

    @Test
    fun decode_acceptsBackupWithoutCashFund() {
        val root = JSONObject(BackupCodec.encode(payload))
        root.remove("cashFundCents")
        val decoded = BackupCodec.decode(root.toString())
        assertNull(decoded.cashFundCents)
    }

    @Test
    fun decode_acceptsEmptyLists() {
        val empty = BackupPayload(
            exportedAtMillis = 0L,
            cashFundCents = 0L,
            users = emptyList(),
            products = emptyList(),
            sales = emptyList(),
            saleItems = emptyList()
        )
        val decoded = BackupCodec.decode(BackupCodec.encode(empty))
        assertEquals(empty, decoded)
    }

    @Test
    fun decode_rejectsTextThatIsNotJson() {
        val error = runCatching { BackupCodec.decode("esto no es json") }.exceptionOrNull()
        assertTrue(error is BackupFormatException)
    }

    @Test
    fun decode_rejectsBackupFromAnotherApp() {
        val root = JSONObject(BackupCodec.encode(payload))
        root.put("app", "otra-app")
        val error = runCatching { BackupCodec.decode(root.toString()) }.exceptionOrNull()
        assertTrue(error is BackupFormatException)
        assertTrue(error!!.message!!.contains("no es un respaldo"))
    }

    @Test
    fun decode_rejectsUnsupportedSchemaVersion() {
        val root = JSONObject(BackupCodec.encode(payload))
        root.put("schemaVersion", 99)
        val error = runCatching { BackupCodec.decode(root.toString()) }.exceptionOrNull()
        assertTrue(error is BackupFormatException)
        assertTrue(error!!.message!!.contains("Versión"))
    }

    @Test
    fun decode_rejectsMissingCollections() {
        val root = JSONObject(BackupCodec.encode(payload))
        root.remove("products")
        val error = runCatching { BackupCodec.decode(root.toString()) }.exceptionOrNull()
        assertTrue(error is BackupFormatException)
        assertTrue(error!!.message!!.contains("incompleto"))
    }

    @Test
    fun decode_rejectsUnknownEnumValues() {
        val root = JSONObject(BackupCodec.encode(payload))
        root.getJSONArray("products").getJSONObject(0).put("origin", "TIENDA_DESCONOCIDA")
        val error = runCatching { BackupCodec.decode(root.toString()) }.exceptionOrNull()
        assertTrue(error is BackupFormatException)
        assertTrue(error!!.message!!.contains("no reconocidos"))
    }

    @Test
    fun decode_rejectsWrongFieldTypes() {
        val root = JSONObject(BackupCodec.encode(payload))
        root.getJSONArray("products").getJSONObject(0).put("basePriceCents", "treinta")
        val error = runCatching { BackupCodec.decode(root.toString()) }.exceptionOrNull()
        assertTrue(error is BackupFormatException)
    }

    @Test
    fun decode_acceptsLegacyBackupWithoutNewFields() {
        // Un respaldo de la versión 1.0.x no trae forma de pago, estado, costos, arqueos ni historial.
        val root = JSONObject(BackupCodec.encode(payload))
        root.remove("cashCounts")
        root.remove("priceHistory")
        val product = root.getJSONArray("products").getJSONObject(0)
        product.remove("costCents")
        val sale = root.getJSONArray("sales").getJSONObject(0)
        sale.remove("paymentMethod")
        sale.remove("status")
        sale.remove("voidedAt")
        sale.remove("voidedByName")
        sale.remove("voidReason")
        root.getJSONArray("saleItems").getJSONObject(0).remove("costCents")

        val decoded = BackupCodec.decode(root.toString())

        assertEquals(com.mssaldos.liquidaciones.domain.model.PaymentMethod.CASH, decoded.sales.single().paymentMethod)
        assertEquals(com.mssaldos.liquidaciones.domain.model.SaleStatus.COMPLETED, decoded.sales.single().status)
        assertEquals(0L, decoded.products.first().costCents)
        assertEquals(0L, decoded.saleItems.single().costCents)
        assertTrue(decoded.cashCounts.isEmpty())
        assertTrue(decoded.priceHistory.isEmpty())
    }
}
