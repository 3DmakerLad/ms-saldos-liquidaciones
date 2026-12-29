package com.mssaldos.liquidaciones.domain.model

/** Roles de la app. El administrador tiene acceso total; el empleado solo operación diaria. */
enum class UserRole(val label: String) {
    ADMIN("Administrador"),
    EMPLOYEE("Empleado")
}
