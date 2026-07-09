package com.sosmoto.app.data

data class Ruta(
    val id: String = "",
    val jefeRutaId: String = "",
    val nombre: String = "",
    val estado: String = ESTADO_PLANIFICADA,
    val fechaInicioMillis: Long = 0L,
    val limiteHorasOffline: Int = 24,
    val finalizadaAtMillis: Long? = null
) {
    val expiraAtMillis: Long
        get() = fechaInicioMillis + limiteHorasOffline * 3_600_000L

    companion object {
        const val ESTADO_PLANIFICADA = "planificada"
        const val ESTADO_EN_CURSO = "en_curso"
        const val ESTADO_FINALIZADA = "finalizada"
        const val ESTADO_CANCELADA = "cancelada"
    }
}
