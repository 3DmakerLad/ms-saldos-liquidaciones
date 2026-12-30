package com.mssaldos.liquidaciones.domain.model

/**
 * Venta registrada.
 *
 * - [paymentMethod]: efectivo (con vuelto y efectivo recibido) o transferencia (sin efectivo).
 * - Las ventas anuladas ([status] = [SaleStatus.VOIDED]) se conservan para auditoría, pero no
 *   suman a los totales ni al efectivo esperado en caja.
 */
data class Sale(
    val id: Long,
    val createdAt: Long,
    val sellerUserId: Long,
    val sellerName: String,
    val totalCents: Long,
    val itemsCount: Int,
    val cashReceivedCents: Long,
    val changeCents: Long,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val status: SaleStatus = SaleStatus.COMPLETED,
    val voidedAt: Long? = null,
    val voidedByName: String? = null,
    val voidReason: String? = null
) {
    val isCash: Boolean get() = paymentMethod == PaymentMethod.CASH
    val isVoided: Boolean get() = status == SaleStatus.VOIDED
    val isCompleted: Boolean get() = status == SaleStatus.COMPLETED
}
