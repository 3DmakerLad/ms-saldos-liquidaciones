package com.mssaldos.liquidaciones.domain.model

/** Tipo de movimiento de respaldo registrado en la tabla `backups`. */
enum class BackupAction(val label: String) {
    EXPORT("Exportado"),
    IMPORT("Importado")
}
