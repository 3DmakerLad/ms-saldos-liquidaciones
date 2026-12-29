package com.mssaldos.liquidaciones.domain.model

/** Registro de un respaldo exportado o importado. */
data class BackupRecord(
    val id: Long,
    val fileName: String,
    val location: String,
    val action: BackupAction,
    val sizeBytes: Long,
    val createdAt: Long,
    val createdByUserId: Long?,
    val createdByName: String?
)
