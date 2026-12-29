package com.mssaldos.liquidaciones.data.local.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.mssaldos.liquidaciones.domain.model.UserRole

/** Usuario de la app. La contraseña se guarda como hash PBKDF2 + salt (nunca en texto plano). */
@Entity(
    tableName = "users",
    indices = [Index(value = ["username"], unique = true)]
)
data class UserEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val username: String,
    val displayName: String,
    val role: UserRole,
    val passwordHash: String,
    val salt: String,
    val isActive: Boolean = true,
    val createdAt: Long
)
