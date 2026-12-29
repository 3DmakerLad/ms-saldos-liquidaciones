package com.mssaldos.liquidaciones.data.backup

import com.mssaldos.liquidaciones.data.local.entity.ProductEntity
import com.mssaldos.liquidaciones.data.local.entity.SaleEntity
import com.mssaldos.liquidaciones.data.local.entity.SaleItemEntity
import com.mssaldos.liquidaciones.data.local.entity.UserEntity
import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.ProductStatus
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
    val saleItems: List<SaleItemEntity>
)

/**
 * Serializa y lee el respaldo en JSON legible.
 *
 * El archivo incluye `app`, `schemaVersion` y el arreglo de usuarios con sus hashes PBKDF2
 * (nunca contraseñas en texto plano), además de productos, ventas, detalle de ventas y el fondo de caja.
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
        put("priceChanged", item.priceChanged)
        put("priceChangedByUserId", item.priceChangedByUserId ?: JSONObject.NULL)
        put("priceChangedByName", item.priceChangedByName ?: JSONObject.NULL)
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
                    changeCents = obj.getLong("changeCents")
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
                    priceChanged = obj.optBoolean("priceChanged", false),
                    priceChangedByUserId = obj.optionalLong("priceChangedByUserId"),
                    priceChangedByName = obj.optionalString("priceChangedByName")
                )
            }

            BackupPayload(
                exportedAtMillis = exportedAt,
                cashFundCents = cashFund,
                users = users,
                products = products,
                sales = sales,
                saleItems = saleItems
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
