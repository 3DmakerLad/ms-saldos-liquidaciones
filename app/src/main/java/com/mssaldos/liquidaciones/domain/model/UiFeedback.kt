package com.mssaldos.liquidaciones.domain.model

/** Tipo de aviso visual para el usuario (éxito, información o error). */
enum class FeedbackKind { SUCCESS, INFO, ERROR }

/** Mensaje breve de retroalimentación que se muestra en pantalla. */
data class UiFeedback(
    val message: String,
    val kind: FeedbackKind = FeedbackKind.INFO
)
