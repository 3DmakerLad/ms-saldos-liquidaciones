package com.mssaldos.liquidaciones.domain.repository

import com.mssaldos.liquidaciones.domain.model.User
import com.mssaldos.liquidaciones.domain.model.UserRole
import kotlinx.coroutines.flow.Flow

/** Resultado de un intento de inicio de sesión. */
sealed interface LoginResult {
    data class Success(val user: User) : LoginResult
    data class Error(val message: String) : LoginResult
}

/** Autenticación y administración de usuarios (2 roles: administrador y empleado). */
interface AuthRepository {

    suspend fun login(username: String, password: String): LoginResult

    fun observeUsers(): Flow<List<User>>

    /** Solo administrador. Crea un usuario activo con contraseña cifrada (PBKDF2). */
    suspend fun createUser(
        actor: User,
        username: String,
        displayName: String,
        role: UserRole,
        password: String
    ): Result<User>

    /** Solo administrador. Cambia la contraseña de cualquier usuario. */
    suspend fun changePassword(actor: User, targetUserId: Long, newPassword: String): Result<Unit>

    /** Solo administrador. Activa o desactiva un usuario; nunca deja el sistema sin administrador activo. */
    suspend fun setUserActive(actor: User, targetUserId: Long, active: Boolean): Result<Unit>
}
