package com.mssaldos.liquidaciones.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mssaldos.liquidaciones.domain.model.PriceChangeSource

/** Historial de cambios de precio base o costo de una prenda. */
@Entity(
    tableName = "price_history",
    indices = [Index(value = ["productId"]), Index(value = ["changedAt"])]
)
data class PriceHistoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val productId: Long,
    val code: String,
    val description: String,
    val oldPriceCents: Long,
    val newPriceCents: Long,
    val source: PriceChangeSource,
    val changedByUserId: Long? = null,
    val changedByName: String,
    val changedAt: Long
)
