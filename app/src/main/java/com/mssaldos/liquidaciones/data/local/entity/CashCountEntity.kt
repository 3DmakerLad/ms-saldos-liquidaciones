package com.mssaldos.liquidaciones.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/** Arqueo de caja guardado: efectivo esperado vs. contado, con su diferencia y observación. */
@Entity(
    tableName = "cash_counts",
    indices = [Index(value = ["createdAt"])]
)
data class CashCountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdAt: Long,
    val countedByUserId: Long,
    val countedByName: String,
    val expectedCents: Long,
    val countedCents: Long,
    val differenceCents: Long,
    val note: String? = null
)
