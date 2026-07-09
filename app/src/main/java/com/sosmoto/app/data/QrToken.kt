package com.sosmoto.app.data

data class QrToken(
    val token: String = "",
    val usuarioId: String = "",
    val activo: Boolean = true,
    val createdAtMillis: Long = 0L
)
