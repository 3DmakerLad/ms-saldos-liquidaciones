package com.mssaldos.liquidaciones.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mssaldos.liquidaciones.domain.model.Origin
import com.mssaldos.liquidaciones.domain.model.ProductStatus

/**
 * Prenda individual del inventario.
 * `code` es el código de barras de la etiqueta del local: único y almacenado como texto
 * (las etiquetas mezclan letras y números y pueden tener distinta longitud).
 */
@Entity(
    tableName = "products",
    indices = [
        Index(value = ["code"], unique = true),
        Index(value = ["status"]),
        Index(value = ["origin"])
    ]
)
data class ProductEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val code: String,
    val description: String,
    /** Precio base en centavos de dólar (USD). */
    val basePriceCents: Long,
    /** Costo de compra en centavos de dólar (0 = no registrado). */
    @ColumnInfo(defaultValue = "0") val costCents: Long = 0L,
    val origin: Origin,
    val status: ProductStatus = ProductStatus.AVAILABLE,
    val entryAt: Long,
    val createdAt: Long,
    val updatedAt: Long,
    val soldAt: Long? = null,
    val saleId: Long? = null
)
