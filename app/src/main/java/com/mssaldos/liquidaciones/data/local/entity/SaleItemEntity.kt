package com.mssaldos.liquidaciones.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mssaldos.liquidaciones.domain.model.Origin

/**
 * Detalle de una venta: una fila por prenda vendida.
 * Guarda precio base y precio final; si el precio se ajustó al vender, registra quién lo cambió.
 */
@Entity(
    tableName = "sale_items",
    foreignKeys = [
        ForeignKey(
            entity = SaleEntity::class,
            parentColumns = ["id"],
            childColumns = ["saleId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = ProductEntity::class,
            parentColumns = ["id"],
            childColumns = ["productId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["saleId"]),
        Index(value = ["productId"]),
        Index(value = ["saleId", "productId"], unique = true)
    ]
)
data class SaleItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val saleId: Long,
    val productId: Long,
    val code: String,
    val description: String,
    val origin: Origin,
    val basePriceCents: Long,
    val salePriceCents: Long,
    val priceChanged: Boolean,
    val priceChangedByUserId: Long? = null,
    val priceChangedByName: String? = null
)
