package com.mssaldos.liquidaciones.data.backup

import com.mssaldos.liquidaciones.data.local.entity.CashCountEntity
import com.mssaldos.liquidaciones.data.local.entity.PriceHistoryEntity
import com.mssaldos.liquidaciones.data.local.entity.ProductEntity
import com.mssaldos.liquidaciones.data.local.entity.SaleEntity
import com.mssaldos.liquidaciones.data.local.entity.SaleItemEntity
import com.mssaldos.liquidaciones.data.local.entity.UserEntity
import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.PaymentMethod
import com.mssaldos.liquidaciones.domain.model.PriceChangeSource
import com.mssaldos.liquidaciones.domain.model.ProductStatus
import com.mssaldos.liquidaciones.domain.model.SaleStatus
import com.mssaldos.liquidaciones.domain.model.UserRole
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Error de formato al leer un respaldo (archivo equivocado, dañado o de otra versión). */
class BackupFormatException(message: String) : Exception(message)

/** Contenido completo de un respaldo local. */
data class BackupPayload(
    val exportedAtMillis: Long,
    val cashFundCents: Long?,
    val users: List<UserEntity>,
    val products: List<ProductEntity>,
    val sales: List<SaleEntity>,
    val saleItems: List<SaleItemEntity>,
    val cashCounts: List<CashCountEntity> = emptyList(),
    val priceHistory: List<PriceHistoryEntity> = emptyList()
)

/**
 * Serializa y lee el respaldo en JSON legible.
 *
 * El archivo incluye `app`, `schemaVersion` y el arreglo de usuarios con sus hashes PBKDF2
 * (nunca contraseñas en texto plano), además de productos, ventas, detalle de ventas, arqueos de
 * caja y el fondo de caja.
 *
 * Compatibilidad: los respaldos creados por la versión 1.0.x no traen forma de pago, estado de la
 * venta, costos ni arqueos. Al leerlos se completan con valores seguros: las ventas quedan como
 * efectivo (CASH) y completadas, los costos en 0 y sin arqueos.
 */
object BackupCodec {

    const val APP_ID = "ms-saldos-liquidaciones"
    const val SCHEMA_VERSION = 1

    // ---------------------------------------------------------------- Encode

    fun encode(payload: BackupPayload): String {
        val root = JSONObject()
        root.put("app", APP_ID)
        root.put("schemaVersion", SCHEMA_VERSION)
        root.put("exportedAtMillis", payload.exportedAtMillis)
        payload.cashFundCents?.let { root.put("cashFundCents", it) }
        root.put("users", JSONArray().apply { payload.users.forEach { put(userToJson(it)) } })
        root.put("products", JSONArray().apply { payload.products.forEach { put(productToJson(it)) } })
        root.put("sales", JSONArray().apply { payload.sales.forEach { put(saleToJson(it)) } })
        root.put("saleItems", JSONArray().apply { payload.saleItems.forEach { put(saleItemToJson(it)) } })
        root.put("cashCounts", JSONArray().apply { payload.cashCounts.forEach { put(cashCountToJson(it)) } })
        root.put("priceHistory", JSONArray().apply { payload.priceHistory.forEach { put(priceHistoryToJson(it)) } })
        return root.toString(2)
    }

    private fun userToJson(user: UserEntity): JSONObject = JSONObject().apply {
        put("id", user.id)
        put("username", user.username)
        put("displayName", user.displayName)
        put("role", user.role.name)
        put("passwordHash", user.passwordHash)
        put("salt", user.salt)
        put("isActive", user.isActive)
        put("createdAt", user.createdAt)
    }

    private fun productToJson(product: ProductEntity): JSONObject = JSONObject().apply {
        put("id", product.id)
        put("code", product.code)
        put("description", product.description)
        put("basePriceCents", product.basePriceCents)
        put("costCents", product.costCents)
        put("origin", product.origin.name)
        put("status", product.status.name)
        put("entryAt", product.entryAt)
        put("createdAt", product.createdAt)
        put("updatedAt", product.updatedAt)
        put("soldAt", product.soldAt ?: JSONObject.NULL)
        put("saleId", product.saleId ?: JSONObject.NULL)
    }

    private fun saleToJson(sale: SaleEntity): JSONObject = JSONObject().apply {
        put("id", sale.id)
        put("createdAt", sale.createdAt)
        put("sellerUserId", sale.sellerUserId)
        put("sellerName", sale.sellerName)
        put("totalCents", sale.totalCents)
        put("itemsCount", sale.itemsCount)
        put("cashReceivedCents", sale.cashReceivedCents)
        put("changeCents", sale.changeCents)
        put("paymentMethod", sale.paymentMethod.name)
        put("status", sale.status.name)
        put("voidedAt", sale.voidedAt ?: JSONObject.NULL)
        put("voidedByName", sale.voidedByName ?: JSONObject.NULL)
        put("voidReason", sale.voidReason ?: JSONObject.NULL)
    }

    private fun saleItemToJson(item: SaleItemEntity): JSONObject = JSONObject().apply {
        put("id", item.id)
        put("saleId", item.saleId)
        put("productId", item.productId)
        put("code", item.code)
        put("description", item.description)
        put("origin", item.origin.name)
        put("basePriceCents", item.basePriceCents)
        put("salePriceCents", item.salePriceCents)
        put("costCents", item.costCents)
        put("priceChanged", item.priceChanged)
        put("priceChangedByUserId", item.priceChangedByUserId ?: JSONObject.NULL)
        put("priceChangedByName", item.priceChangedByName ?: JSONObject.NULL)
    }

    private fun cashCountToJson(count: CashCountEntity): JSONObject = JSONObject().apply {
        put("id", count.id)
        put("createdAt", count.createdAt)
        put("countedByUserId", count.countedByUserId)
        put("countedByName", count.countedByName)
        put("expectedCents", count.expectedCents)
        put("countedCents", count.countedCents)
        put("differenceCents", count.differenceCents)
        put("note", count.note ?: JSONObject.NULL)
    }

    private fun priceHistoryToJson(change: PriceHistoryEntity): JSONObject = JSONObject().apply {
        put("id", change.id)
        put("productId", change.productId)
        put("code", change.code)
        put("description", change.description)
        put("oldPriceCents", change.oldPriceCents)
        put("newPriceCents", change.newPriceCents)
        put("source", change.source.name)
        put("changedByUserId", change.changedByUserId ?: JSONObject.NULL)
        put("changedByName", change.changedByName)
        put("changedAt", change.changedAt)
    }

    // ---------------------------------------------------------------- Decode

    fun decode(text: String): BackupPayload {
        val root = try {
            JSONObject(text)
        } catch (e: JSONException) {
            throw BackupFormatException("El archivo no es un respaldo válido (no se pudo leer el JSON).")
        }

        if (root.optString("app") != APP_ID) {
            throw BackupFormatException("El archivo no es un respaldo de MS Saldos y Liquidaciones.")
        }
        val version = root.optInt("schemaVersion", -1)
        if (version != SCHEMA_VERSION) {
            throw BackupFormatException("Versión de respaldo no compatible ($version). Esta app usa la versión $SCHEMA_VERSION.")
        }

        return try {
            val exportedAt = root.optLong("exportedAtMillis", 0L)
            val cashFund = if (root.has("cashFundCents") && !root.isNull("cashFundCents")) {
                root.getLong("cashFundCents")
            } else {
                null
            }

            val users = root.getJSONArray("users").mapObjects { obj ->
                UserEntity(
                    id = obj.getLong("id"),
                    username = obj.getString("username"),
                    displayName = obj.getString("displayName"),
                    role = UserRole.valueOf(obj.getString("role")),
                    passwordHash = obj.getString("passwordHash"),
                    salt = obj.getString("salt"),
                    isActive = obj.optBoolean("isActive", true),
                    createdAt = obj.getLong("createdAt")
                )
            }

            val products = root.getJSONArray("products").mapObjects { obj ->
                ProductEntity(
                    id = obj.getLong("id"),
                    code = obj.getString("code"),
                    description = obj.getString("description"),
                    basePriceCents = obj.getLong("basePriceCents"),
                    costCents = obj.optLong("costCents", 0L),
                    origin = Origin.valueOf(obj.getString("origin")),
                    status = ProductStatus.valueOf(obj.getString("status")),
                    entryAt = obj.getLong("entryAt"),
                    createdAt = obj.getLong("createdAt"),
                    updatedAt = obj.getLong("updatedAt"),
                    soldAt = obj.optionalLong("soldAt"),
                    saleId = obj.optionalLong("saleId")
                )
            }

            val sales = root.getJSONArray("sales").mapObjects { obj ->
                SaleEntity(
                    id = obj.getLong("id"),
                    createdAt = obj.getLong("createdAt"),
                    sellerUserId = obj.getLong("sellerUserId"),
                    sellerName = obj.getString("sellerName"),
                    totalCents = obj.getLong("totalCents"),
                    itemsCount = obj.getInt("itemsCount"),
                    cashReceivedCents = obj.getLong("cashReceivedCents"),
                    changeCents = obj.getLong("changeCents"),
                    paymentMethod = PaymentMethod.valueOf(obj.optString("paymentMethod", PaymentMethod.CASH.name)),
                    status = SaleStatus.valueOf(obj.optString("status", SaleStatus.COMPLETED.name)),
                    voidedAt = obj.optionalLong("voidedAt"),
                    voidedByName = obj.optionalString("voidedByName"),
                    voidReason = obj.optionalString("voidReason")
                )
            }

            val saleItems = root.getJSONArray("saleItems").mapObjects { obj ->
                SaleItemEntity(
                    id = obj.getLong("id"),
                    saleId = obj.getLong("saleId"),
                    productId = obj.getLong("productId"),
                    code = obj.getString("code"),
                    description = obj.getString("description"),
                    origin = Origin.valueOf(obj.getString("origin")),
                    basePriceCents = obj.getLong("basePriceCents"),
                    salePriceCents = obj.getLong("salePriceCents"),
                    costCents = obj.optLong("costCents", 0L),
                    priceChanged = obj.optBoolean("priceChanged", false),
                    priceChangedByUserId = obj.optionalLong("priceChangedByUserId"),
                    priceChangedByName = obj.optionalString("priceChangedByName")
                )
            }

            val cashCounts = if (root.has("cashCounts") && !root.isNull("cashCounts")) {
                root.getJSONArray("cashCounts").mapObjects { obj ->
                    CashCountEntity(
                        id = obj.getLong("id"),
                        createdAt = obj.getLong("createdAt"),
                        countedByUserId = obj.getLong("countedByUserId"),
                        countedByName = obj.getString("countedByName"),
                        expectedCents = obj.getLong("expectedCents"),
                        countedCents = obj.getLong("countedCents"),
                        differenceCents = obj.getLong("differenceCents"),
                        note = obj.optionalString("note")
                    )
                }
            } else {
                emptyList()
            }

            val priceHistory = if (root.has("priceHistory") && !root.isNull("priceHistory")) {
                root.getJSONArray("priceHistory").mapObjects { obj ->
                    PriceHistoryEntity(
                        id = obj.getLong("id"),
                        productId = obj.getLong("productId"),
                        code = obj.getString("code"),
                        description = obj.getString("description"),
                        oldPriceCents = obj.getLong("oldPriceCents"),
                        newPriceCents = obj.getLong("newPriceCents"),
                        source = PriceChangeSource.valueOf(obj.optString("source", PriceChangeSource.EDIT.name)),
                        changedByUserId = obj.optionalLong("changedByUserId"),
                        changedByName = obj.optString("changedByName", "Sistema"),
                        changedAt = obj.getLong("changedAt")
                    )
                }
            } else {
                emptyList()
            }

            BackupPayload(
                exportedAtMillis = exportedAt,
                cashFundCents = cashFund,
                users = users,
                products = products,
                sales = sales,
                saleItems = saleItems,
                cashCounts = cashCounts,
                priceHistory = priceHistory
            )
        } catch (e: JSONException) {
            throw BackupFormatException("El respaldo está incompleto o dañado: ${e.message}")
        } catch (e: IllegalArgumentException) {
            throw BackupFormatException("El respaldo contiene valores no reconocidos: ${e.message}")
        }
    }

    private fun JSONObject.optionalLong(key: String): Long? =
        if (isNull(key)) null else getLong(key)

    private fun JSONObject.optionalString(key: String): String? =
        if (isNull(key)) null else getString(key)

    private inline fun <T> JSONArray.mapObjects(transform: (JSONObject) -> T): List<T> =
        (0 until length()).map { index -> transform(getJSONObject(index)) }
}
