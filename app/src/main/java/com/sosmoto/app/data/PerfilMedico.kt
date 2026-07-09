package com.sosmoto.app.data

// Denormalizado a propósito: nombreCompleto y rut viven acá (no solo en Usuario)
// para que la vista pública pueda leer este único documento sin que las reglas de
// Firestore necesiten exponer la colección de cuentas (que sí tiene email/telefono).
data class PerfilMedico(
    val uid: String = "",
    val nombreCompleto: String = "",
    val rut: String = "",
    val tipoSangre: String = "",
    val condicionesCriticas: String = "",
    val medicamentosActuales: String = "",
    val consentimientoVisibilidadPublica: Boolean = false,
    val updatedAtMillis: Long = 0L
)
