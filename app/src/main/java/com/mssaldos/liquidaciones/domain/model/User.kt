package com.mssaldos.liquidaciones.domain.model

/** Usuario de la app (sin credenciales; las credenciales viven solo en la capa de datos). */
data class User(
    val id: Long,
    val username: String,
    val displayName: String,
    val role: UserRole,
    val isActive: Boolean
)
