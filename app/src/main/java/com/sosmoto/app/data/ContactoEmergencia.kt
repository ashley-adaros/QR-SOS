package com.sosmoto.app.data

import kotlinx.serialization.Serializable

@Serializable
data class ContactoEmergencia(
    val id: String = "",
    val nombre: String = "",
    val relacion: String = "",
    val telefono: String = "",
    val prioridad: Int = 1
)
