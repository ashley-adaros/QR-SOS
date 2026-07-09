package com.sosmoto.app.offline

import androidx.room.Entity
import androidx.room.PrimaryKey

// Copia mínima de emergencia: solo lo necesario para un incidente, no el perfil
// completo. expiraAtMillis viaja con la fila para que la app pueda negar la
// lectura aunque el dispositivo siga sin señal después de vencida la ruta.
@Entity(tableName = "nomina_offline")
data class NominaOfflineEntity(
    @PrimaryKey val id: String,
    val rutaId: String,
    val usuarioId: String,
    val nombreCompleto: String,
    val rut: String,
    val tipoSangre: String,
    val condicionesCriticas: String,
    val medicamentosActuales: String,
    val contactosJson: String,
    val expiraAtMillis: Long
)
