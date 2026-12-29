package com.mssaldos.liquidaciones.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Venta confirmada. Todos los importes están en centavos de dólar.
 * El efectivo recibido y el vuelto quedan registrados para el control de caja
 * (fondo de caja para dar suelto + ventas en efectivo).
 */
@Entity(
    tableName = "sales",
    indices = [Index(value = ["createdAt"])]
)
data class SaleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val createdAt: Long,
    val sellerUserId: Long,
    val sellerName: String,
    val totalCents: Long,
    val itemsCount: Int,
    val cashReceivedCents: Long,
    val changeCents: Long
)
