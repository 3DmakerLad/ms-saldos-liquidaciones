package com.mssaldos.liquidaciones.domain.model

/** Origen de la ropa que llega al local. */
enum class Origin(val label: String) {
    MS_STORE("MS Store"),
    REDI_STORE("Redi Store");

    companion object {
        /** Acepta el nombre del enum o la etiqueta visible (sin distinguir mayúsculas ni espacios extra). */
        fun fromLabel(raw: String?): Origin? {
            val value = raw?.trim()?.lowercase().orEmpty()
            if (value.isEmpty()) return null
            return entries.firstOrNull { it.name.lowercase() == value || it.label.lowercase() == value }
        }
    }
}
