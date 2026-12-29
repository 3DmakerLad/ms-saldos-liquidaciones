package com.mssaldos.liquidaciones.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mssaldos.liquidaciones.domain.model.BackupAction

/** Historial de respaldos exportados e importados. */
@Entity(
    tableName = "backups",
    indices = [Index(value = ["createdAt"])]
)
data class BackupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    /** Ruta o URI legible del archivo de respaldo. */
    val location: String,
    val action: BackupAction,
    val sizeBytes: Long,
    val createdAt: Long,
    val createdByUserId: Long? = null,
    val createdByName: String? = null
)
