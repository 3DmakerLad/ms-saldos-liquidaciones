package com.mssaldos.liquidaciones.data.repository

import com.mssaldos.liquidaciones.data.local.dao.UserDao
import com.mssaldos.liquidaciones.data.local.entity.UserEntity
import com.mssaldos.liquidaciones.data.security.PasswordHasher
import com.mssaldos.liquidaciones.domain.model.User
import com.mssaldos.liquidaciones.domain.model.UserRole
import com.mssaldos.liquidaciones.domain.repository.AuthRepository
import com.mssaldos.liquidaciones.domain.repository.LoginResult
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Autenticación local contra Room. Las contraseñas nunca se guardan en texto plano:
 * se usa PBKDF2-HMAC-SHA256 con salt aleatorio (ver [PasswordHasher]).
 */
@Singleton
class AuthRepositoryImpl @Inject constructor(
    private val userDao: UserDao,
    private val passwordHasher: PasswordHasher,
    private val clock: Clock
) : AuthRepository {

    private val hashingDispatcher: CoroutineDispatcher = Dispatchers.Default

    override suspend fun login(username: String, password: String): LoginResult {
        val user = userDao.findByUsername(username.trim())
            ?: return LoginResult.Error(INVALID_CREDENTIALS)

        val valid = withContext(hashingDispatcher) {
            passwordHasher.verify(password, user.salt, user.passwordHash)
        }
        if (!valid) return LoginResult.Error(INVALID_CREDENTIALS)
        if (!user.isActive) {
            return LoginResult.Error("Este usuario está desactivado. Contacta al administrador.")
        }
        return LoginResult.Success(user.toDomain())
    }

    override fun observeUsers(): Flow<List<User>> =
        userDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun createUser(
        actor: User,
        username: String,
        displayName: String,
        role: UserRole,
        password: String
    ): Result<User> {
        requireAdmin<User>(actor)?.let { return it }

        val cleanUsername = username.trim().lowercase()
        val cleanName = displayName.trim()
        if (!USERNAME_REGEX.matches(cleanUsername)) {
            return Result.failure(
                IllegalArgumentException(
                    "El usuario debe tener entre 3 y 20 caracteres, sin espacios " +
                        "(letras minúsculas, números, punto, guion o guion bajo)."
                )
            )
        }
        if (cleanName.isEmpty() || cleanName.length > 40) {
            return Result.failure(IllegalArgumentException("El nombre debe tener entre 1 y 40 caracteres."))
        }
        if (password.length < MIN_PASSWORD_LENGTH) {
            return Result.failure(IllegalArgumentException("La contraseña debe tener al menos $MIN_PASSWORD_LENGTH caracteres."))
        }
        if (userDao.findByUsername(cleanUsername) != null) {
            return Result.failure(IllegalStateException("Ya existe un usuario con ese nombre."))
        }

        val salt = passwordHasher.newSalt()
        val hash = withContext(hashingDispatcher) { passwordHasher.hash(password, salt) }
        val entity = UserEntity(
            username = cleanUsername,
            displayName = cleanName,
            role = role,
            passwordHash = hash,
            salt = salt,
            isActive = true,
            createdAt = clock.millis()
        )
        val id = runCatching { userDao.insert(entity) }.getOrElse {
            return Result.failure(IllegalStateException("No se pudo crear el usuario (puede que ya exista)."))
        }
        return Result.success(entity.copy(id = id).toDomain())
    }

    override suspend fun changePassword(actor: User, targetUserId: Long, newPassword: String): Result<Unit> {
        requireAdmin<Unit>(actor)?.let { return it }

        if (newPassword.length < MIN_PASSWORD_LENGTH) {
            return Result.failure(IllegalArgumentException("La contraseña debe tener al menos $MIN_PASSWORD_LENGTH caracteres."))
        }
        val target = userDao.findById(targetUserId)
            ?: return Result.failure(IllegalStateException("El usuario ya no existe."))

        val salt = passwordHasher.newSalt()
        val hash = withContext(hashingDispatcher) { passwordHasher.hash(newPassword, salt) }
        userDao.updatePassword(target.id, hash, salt)
        return Result.success(Unit)
    }

    override suspend fun setUserActive(actor: User, targetUserId: Long, active: Boolean): Result<Unit> {
        requireAdmin<Unit>(actor)?.let { return it }

        val target = userDao.findById(targetUserId)
            ?: return Result.failure(IllegalStateException("El usuario ya no existe."))

        if (!active) {
            if (target.id == actor.id) {
                return Result.failure(IllegalStateException("No puedes desactivar tu propio usuario."))
            }
            if (target.role == UserRole.ADMIN && target.isActive && userDao.countActiveAdmins() <= 1) {
                return Result.failure(IllegalStateException("Debe quedar al menos un administrador activo."))
            }
        }
        userDao.setActive(target.id, active)
        return Result.success(Unit)
    }

    private fun <T> requireAdmin(actor: User): Result<T>? =
        if (actor.role == UserRole.ADMIN) {
            null
        } else {
            Result.failure(SecurityException("Solo el administrador puede administrar usuarios."))
        }

    companion object {
        const val MIN_PASSWORD_LENGTH = 6
        const val INVALID_CREDENTIALS = "Usuario o contraseña incorrectos."
        private val USERNAME_REGEX = Regex("^[a-z0-9._-]{3,20}$")
    }
}
