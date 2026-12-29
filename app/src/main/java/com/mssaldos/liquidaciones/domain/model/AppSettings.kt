package com.mssaldos.liquidaciones.domain.model

/**
 * Configuración del local guardada en el dispositivo.
 *
 * @property cashFundCents Fondo de caja: efectivo que siempre se deja en caja para dar vuelto
 * (suelto). Se usa en ventas (efectivo recibido / vuelto) y en el reporte de caja.
 */
data class AppSettings(
    val cashFundCents: Long = 0L
)
