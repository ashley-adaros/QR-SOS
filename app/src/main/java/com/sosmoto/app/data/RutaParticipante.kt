package com.sosmoto.app.data

// nombreCompleto/tipoSangre están denormalizados desde perfilesMedicos al momento
// del escaneo para poder listar la nómina sin leer el perfil de cada piloto.
data class RutaParticipante(
    val id: String = "",
    val rutaId: String = "",
    val usuarioId: String = "",
    val rolEnRuta: String = ROL_PILOTO,
    val estadoParticipacion: String = ESTADO_CONFIRMADO,
    val escaneadoAtMillis: Long = 0L,
    val nombreCompleto: String = "",
    val tipoSangre: String = ""
) {
    companion object {
        const val ROL_JEFE_RUTA = "jefe_ruta"
        const val ROL_PILOTO = "piloto"
        const val ESTADO_CONFIRMADO = "confirmado"
        const val ESTADO_RETIRADO = "retirado"
        const val ESTADO_INCIDENTE = "incidente"
    }
}
