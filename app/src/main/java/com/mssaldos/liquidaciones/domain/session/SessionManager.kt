package com.mssaldos.liquidaciones.domain.session

import com.mssaldos.liquidaciones.domain.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Sesión en memoria del usuario que inició sesión.
 * La app es de un solo celular: al cerrar la app se pide iniciar sesión otra vez.
 */
@Singleton
class SessionManager @Inject constructor() {

    private val _currentUser = MutableStateFlow<User?>(null)
    val currentUser: StateFlow<User?> = _currentUser.asStateFlow()

    /** Aviso para mostrar una sola vez en la pantalla de login (p. ej. tras restaurar un respaldo). */
    private val _notice = MutableStateFlow<String?>(null)
    val notice: StateFlow<String?> = _notice.asStateFlow()

    fun setUser(user: User) {
        _currentUser.value = user
    }

    fun logout(notice: String? = null) {
        _currentUser.value = null
        _notice.value = notice
    }

    fun postNotice(message: String) {
        _notice.value = message
    }

    fun clearNotice() {
        _notice.value = null
    }
}
