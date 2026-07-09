package com.sosmoto.app.data

import android.content.Context
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.FirebaseFirestore
import com.sosmoto.app.offline.NominaOfflineEntity
import com.sosmoto.app.offline.OfflineDatabaseProvider
import java.util.UUID
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private const val COLLECTION_RUTAS = "rutas"
private const val COLLECTION_PARTICIPANTES = "rutaParticipantes"

// Gestiona rutas de moto-grupo y su nómina. La lectura ante un incidente siempre
// se resuelve contra la caché local cifrada (ver com.sosmoto.app.offline) — nunca
// contra Firestore — para que funcione igual con o sin señal.
class RutaRepository(context: Context, private val profileRepository: EmergencyProfileRepository) {
    private val appContext = context.applicationContext

    private val firebaseReady: Boolean = try {
        FirebaseApp.getInstance()
        true
    } catch (e: IllegalStateException) {
        false
    }

    private val firestore: FirebaseFirestore? by lazy { if (firebaseReady) FirebaseFirestore.getInstance() else null }
    private val offlineDb by lazy { OfflineDatabaseProvider.get(appContext) }

    private val localRutas = MutableStateFlow<Map<String, Ruta>>(emptyMap())
    private val localParticipantes = MutableStateFlow<Map<String, List<RutaParticipante>>>(emptyMap())

    suspend fun crearRuta(jefeRutaId: String, nombre: String, limiteHorasOffline: Int): Ruta {
        val ruta = Ruta(
            id = UUID.randomUUID().toString(),
            jefeRutaId = jefeRutaId,
            nombre = nombre,
            estado = Ruta.ESTADO_PLANIFICADA,
            fechaInicioMillis = System.currentTimeMillis(),
            limiteHorasOffline = limiteHorasOffline
        )
        val firestoreDb = firestore
        if (firestoreDb != null) {
            firestoreDb.collection(COLLECTION_RUTAS).document(ruta.id).set(ruta).await()
        } else {
            localRutas.value = localRutas.value + (ruta.id to ruta)
        }

        val perfilJefe = profileRepository.profileFlow(jefeRutaId).first()
        upsertParticipante(
            RutaParticipante(
                id = UUID.randomUUID().toString(),
                rutaId = ruta.id,
                usuarioId = jefeRutaId,
                rolEnRuta = RutaParticipante.ROL_JEFE_RUTA,
                estadoParticipacion = RutaParticipante.ESTADO_CONFIRMADO,
                escaneadoAtMillis = System.currentTimeMillis(),
                nombreCompleto = perfilJefe?.nombreCompleto.orEmpty().ifBlank { "Jefe de ruta" },
                tipoSangre = perfilJefe?.tipoSangre.orEmpty()
            )
        )
        return ruta
    }

    fun misRutasFlow(jefeRutaId: String): Flow<List<Ruta>> {
        val firestoreDb = firestore
        return if (firestoreDb != null) {
            callbackFlow {
                val registration = firestoreDb.collection(COLLECTION_RUTAS)
                    .whereEqualTo("jefeRutaId", jefeRutaId)
                    .addSnapshotListener { snapshot, _ ->
                        val rutas = snapshot?.documents
                            ?.mapNotNull { it.toObject(Ruta::class.java) }
                            ?.sortedByDescending { it.fechaInicioMillis }
                            .orEmpty()
                        trySend(rutas)
                    }
                awaitClose { registration.remove() }
            }
        } else {
            localRutas.map { map ->
                map.values.filter { it.jefeRutaId == jefeRutaId }.sortedByDescending { it.fechaInicioMillis }
            }
        }
    }

    fun rutaFlow(rutaId: String): Flow<Ruta?> {
        val firestoreDb = firestore
        return if (firestoreDb != null) {
            callbackFlow {
                val registration = firestoreDb.collection(COLLECTION_RUTAS).document(rutaId)
                    .addSnapshotListener { snapshot, _ -> trySend(snapshot?.toObject(Ruta::class.java)) }
                awaitClose { registration.remove() }
            }
        } else {
            localRutas.map { it[rutaId] }
        }
    }

    fun participantesFlow(rutaId: String): Flow<List<RutaParticipante>> {
        val firestoreDb = firestore
        return if (firestoreDb != null) {
            callbackFlow {
                val registration = firestoreDb.collection(COLLECTION_PARTICIPANTES)
                    .whereEqualTo("rutaId", rutaId)
                    .addSnapshotListener { snapshot, _ ->
                        val participantes = snapshot?.documents
                            ?.mapNotNull { it.toObject(RutaParticipante::class.java) }
                            ?.sortedBy { it.nombreCompleto }
                            .orEmpty()
                        trySend(participantes)
                    }
                awaitClose { registration.remove() }
            }
        } else {
            localParticipantes.map { it[rutaId].orEmpty().sortedBy { p -> p.nombreCompleto } }
        }
    }

    // Idempotente: volver a escanear a alguien que ya está en la nómina no crea un
    // duplicado, solo confirma que sigue en la ruta.
    suspend fun escanearParticipante(rutaId: String, token: String): Result<RutaParticipante> {
        val qrToken = profileRepository.resolveToken(token)
            ?: return Result.failure(IllegalStateException("QR no reconocido"))
        if (!qrToken.activo) return Result.failure(IllegalStateException("Este QR fue revocado por su dueño"))

        val yaEnNomina = participantesFlow(rutaId).first().find { it.usuarioId == qrToken.usuarioId }
        if (yaEnNomina != null) return Result.success(yaEnNomina)

        val perfil = profileRepository.profileFlow(qrToken.usuarioId).first()
        val nuevo = RutaParticipante(
            id = UUID.randomUUID().toString(),
            rutaId = rutaId,
            usuarioId = qrToken.usuarioId,
            rolEnRuta = RutaParticipante.ROL_PILOTO,
            estadoParticipacion = RutaParticipante.ESTADO_CONFIRMADO,
            escaneadoAtMillis = System.currentTimeMillis(),
            nombreCompleto = perfil?.nombreCompleto.orEmpty().ifBlank { "Piloto" },
            tipoSangre = perfil?.tipoSangre.orEmpty()
        )
        upsertParticipante(nuevo)
        return Result.success(nuevo)
    }

    private suspend fun upsertParticipante(participante: RutaParticipante) {
        val firestoreDb = firestore
        if (firestoreDb != null) {
            firestoreDb.collection(COLLECTION_PARTICIPANTES).document(participante.id).set(participante).await()
        } else {
            val current = localParticipantes.value[participante.rutaId].orEmpty()
            localParticipantes.value = localParticipantes.value +
                (participante.rutaId to (current.filterNot { it.usuarioId == participante.usuarioId } + participante))
        }
    }

    // Descarga y cifra localmente el subconjunto médico mínimo de cada confirmado
    // ANTES de salir a ruta — la lectura ante un incidente ya no dependerá de la red.
    suspend fun iniciarRuta(rutaId: String) {
        val ruta = rutaFlow(rutaId).first() ?: return
        actualizarEstadoRuta(rutaId, Ruta.ESTADO_EN_CURSO)

        val participantes = participantesFlow(rutaId).first()
        val entidades = participantes.mapNotNull { participante ->
            val perfil = profileRepository.profileFlow(participante.usuarioId).first()
            if (perfil == null || !perfil.consentimientoVisibilidadPublica) return@mapNotNull null
            val contactos = profileRepository.contactosFlow(participante.usuarioId).first()
            NominaOfflineEntity(
                id = "${rutaId}_${participante.usuarioId}",
                rutaId = rutaId,
                usuarioId = participante.usuarioId,
                nombreCompleto = perfil.nombreCompleto,
                rut = perfil.rut,
                tipoSangre = perfil.tipoSangre,
                condicionesCriticas = perfil.condicionesCriticas,
                medicamentosActuales = perfil.medicamentosActuales,
                contactosJson = Json.encodeToString(contactos),
                expiraAtMillis = ruta.expiraAtMillis
            )
        }
        offlineDb.nominaOfflineDao().upsertAll(entidades)
    }

    // Disparador 1 del ciclo de vida de privacidad: cerrar la ruta revoca el acceso
    // de inmediato y purga la caché física del dispositivo.
    suspend fun finalizarRuta(rutaId: String) {
        actualizarEstadoRuta(rutaId, Ruta.ESTADO_FINALIZADA, finalizadaAtMillis = System.currentTimeMillis())
        offlineDb.nominaOfflineDao().deleteByRuta(rutaId)
    }

    // Disparador 2 (failsafe): se debe invocar al reabrir la app o recuperar señal,
    // por si el Jefe de Ruta nunca marcó la ruta como finalizada.
    suspend fun purgarNominasVencidas() {
        offlineDb.nominaOfflineDao().purgeExpired(System.currentTimeMillis())
    }

    fun nominaOfflineFlow(rutaId: String) = offlineDb.nominaOfflineDao().observeByRuta(rutaId)

    private suspend fun actualizarEstadoRuta(rutaId: String, estado: String, finalizadaAtMillis: Long? = null) {
        val firestoreDb = firestore
        if (firestoreDb != null) {
            val updates = mutableMapOf<String, Any>("estado" to estado)
            if (finalizadaAtMillis != null) updates["finalizadaAtMillis"] = finalizadaAtMillis
            firestoreDb.collection(COLLECTION_RUTAS).document(rutaId).update(updates).await()
        } else {
            val actual = localRutas.value[rutaId] ?: return
            localRutas.value = localRutas.value + (rutaId to actual.copy(
                estado = estado,
                finalizadaAtMillis = finalizadaAtMillis ?: actual.finalizadaAtMillis
            ))
        }
    }
}
