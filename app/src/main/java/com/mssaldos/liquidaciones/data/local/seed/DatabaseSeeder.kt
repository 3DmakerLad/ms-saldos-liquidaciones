package com.mssaldos.liquidaciones.data.local.seed

import com.mssaldos.liquidaciones.data.local.dao.UserDao
import com.mssaldos.liquidaciones.data.local.entity.UserEntity
import com.mssaldos.liquidaciones.data.security.PasswordHasher
import com.mssaldos.liquidaciones.domain.model.UserRole
import java.time.Clock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Seed inicial: 1 administrador y 1 empleado de ejemplo.
 * Credenciales SOLO para pruebas (documentadas en README):
 *   admin / admin123
 *   empleado / empleado123
 */
@Singleton
class DatabaseSeeder @Inject constructor(
    private val userDao: UserDao,
    private val passwordHasher: PasswordHasher,
    private val clock: Clock
) {
    suspend fun seedIfNeeded() {
        if (userDao.count() > 0) return

        val now = clock.millis()
        val adminSalt = passwordHasher.newSalt()
        val employeeSalt = passwordHasher.newSalt()

        val users = listOf(
            UserEntity(
                username = DEFAULT_ADMIN_USERNAME,
                displayName = "Administrador",
                role = UserRole.ADMIN,
                passwordHash = passwordHasher.hash(DEFAULT_ADMIN_PASSWORD, adminSalt),
                salt = adminSalt,
                isActive = true,
                createdAt = now
            ),
            UserEntity(
                username = DEFAULT_EMPLOYEE_USERNAME,
                displayName = "Empleado",
                role = UserRole.EMPLOYEE,
                passwordHash = passwordHasher.hash(DEFAULT_EMPLOYEE_PASSWORD, employeeSalt),
                salt = employeeSalt,
                isActive = true,
                createdAt = now
            )
        )
        userDao.insertAll(users)
    }

    companion object {
        const val DEFAULT_ADMIN_USERNAME = "admin"
        const val DEFAULT_ADMIN_PASSWORD = "admin123"
        const val DEFAULT_EMPLOYEE_USERNAME = "empleado"
        const val DEFAULT_EMPLOYEE_PASSWORD = "empleado123"
    }
}
