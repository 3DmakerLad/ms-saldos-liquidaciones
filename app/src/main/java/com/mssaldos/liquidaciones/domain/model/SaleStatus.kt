package com.mssaldos.liquidaciones.domain.model

/** Estado de una venta. Una venta anulada se conserva en el historial pero no suma a los totales. */
enum class SaleStatus(val label: String) {
    COMPLETED("Completada"),
    VOIDED("Anulada")
}
