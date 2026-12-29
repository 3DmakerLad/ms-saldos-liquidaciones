package com.mssaldos.liquidaciones.ui.session

import androidx.lifecycle.ViewModel
import com.mssaldos.liquidaciones.domain.model.User
import com.mssaldos.liquidaciones.domain.session.SessionManager
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/** Expone la sesión actual (usuario logueado) y permite cerrar sesión. */
@HiltViewModel
class SessionViewModel @Inject constructor(
    private val sessionManager: SessionManager
) : ViewModel() {

    val currentUser: StateFlow<User?> = sessionManager.currentUser
    val notice: StateFlow<String?> = sessionManager.notice

    fun logout() {
        sessionManager.logout()
    }

    fun clearNotice() {
        sessionManager.clearNotice()
    }

    fun postNotice(message: String) {
        sessionManager.postNotice(message)
    }
}
