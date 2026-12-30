package com.mssaldos.liquidaciones.domain.model

/** Forma de pago con la que se cobró una venta. */
enum class PaymentMethod(val label: String) {
    /** Cobro en efectivo: calcula vuelto y suma al efectivo esperado en caja. */
    CASH("Efectivo"),

    /** Cobro por transferencia: se registra el total, sin efectivo ni vuelto, y no suma a la caja. */
    TRANSFER("Transferencia")
}
