package com.mssaldos.liquidaciones.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mssaldos.liquidaciones.domain.model.PaymentMethod
import com.mssaldos.liquidaciones.domain.model.SaleStatus

/**
 * Venta confirmada. Todos los importes están en centavos de dólar.
 *
 * - [paymentMethod]: CASH (efectivo, con efectivo recibido y vuelto) o TRANSFER (transferencia,
 *   sin efectivo ni vuelto).
 * - [status]: COMPLETED o VOIDED. Una venta anulada conserva sus datos y el motivo, pero no suma
 *   a los totales ni al efectivo esperado en caja.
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
    val changeCents: Long,
    @ColumnInfo(defaultValue = "'CASH'") val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    @ColumnInfo(defaultValue = "'COMPLETED'") val status: SaleStatus = SaleStatus.COMPLETED,
    val voidedAt: Long? = null,
    val voidedByName: String? = null,
    val voidReason: String? = null
)
