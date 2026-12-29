package com.mssaldos.liquidaciones.domain.usecase.auth

import com.mssaldos.liquidaciones.domain.repository.AuthRepository
import com.mssaldos.liquidaciones.domain.repository.LoginResult
import com.mssaldos.liquidaciones.domain.session.SessionManager
import javax.inject.Inject

/** Valida los campos, autentica contra la base local y guarda la sesión en memoria. */
class LoginUseCase @Inject constructor(
    private val authRepository: AuthRepository,
    private val sessionManager: SessionManager
) {
    suspend operator fun invoke(username: String, password: String): LoginResult {
        if (username.isBlank() || password.isBlank()) {
            return LoginResult.Error("Ingresa tu usuario y contraseña.")
        }
        val result = authRepository.login(username.trim(), password)
        if (result is LoginResult.Success) {
            sessionManager.setUser(result.user)
        }
        return result
    }
}
