package com.sosmoto.app.data

import com.google.firebase.FirebaseApp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore
import java.util.UUID
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private const val COLLECTION_PERFILES = "perfilesMedicos"
private const val COLLECTION_CONTACTOS = "contactosEmergencia"
private const val SUBCOLLECTION_ITEMS = "items"
private const val COLLECTION_QR = "qrCodes"

// Repositorio con dos modos, igual que en PASO: si hay un proyecto Firebase real
// configurado (google-services.json presente) usa Firestore/Auth, que traen cola de
// escritura offline y sincronización automática. Si no, cae a un store en memoria
// con la misma forma — así el scaffold (Fase 1) se puede probar hoy sin depender de
// un proyecto Firebase real. La autenticación local NO es segura (hash trivial): solo
// sirve para probar el flujo antes de tener Firebase Auth real.
class EmergencyProfileRepository {
    private val firebaseReady: Boolean = try {
        FirebaseApp.getInstance()
        true
    } catch (e: IllegalStateException) {
        false
    }

    private val firestore: FirebaseFirestore? by lazy { if (firebaseReady) FirebaseFirestore.getInstance() else null }
    private val auth: FirebaseAuth? by lazy { if (firebaseReady) FirebaseAuth.getInstance() else null }

    val isConnectedToFirebase: Boolean get() = firebaseReady

    private data class LocalAccount(val uid: String, val email: String, val passwordHash: Int)
    private val localAccounts = mutableListOf<LocalAccount>()
    private val localSession = MutableStateFlow<String?>(null)
    private val localProfiles = MutableStateFlow<Map<String, PerfilMedico>>(emptyMap())
    private val localContactos = MutableStateFlow<Map<String, List<ContactoEmergencia>>>(emptyMap())
    private val localQrTokens = MutableStateFlow<Map<String, QrToken>>(emptyMap())

    val currentUserId: String?
        get() = auth?.currentUser?.uid ?: localSession.value

    val currentUserIdFlow: Flow<String?>
        get() {
            val currentAuth = auth
            return if (currentAuth != null) {
                callbackFlow {
                    val listener = FirebaseAuth.AuthStateListener { trySend(it.currentUser?.uid) }
                    currentAuth.addAuthStateListener(listener)
                    awaitClose { currentAuth.removeAuthStateListener(listener) }
                }
            } else {
                localSession
            }
        }

    suspend fun signUp(email: String, password: String): Result<String> {
        val currentAuth = auth
        return if (currentAuth != null) {
            runCatching { currentAuth.createUserWithEmailAndPassword(email, password).await().user!!.uid }
        } else {
            if (localAccounts.any { it.email == email }) {
                Result.failure(IllegalStateException("Ya existe una cuenta con ese correo"))
            } else {
                val uid = UUID.randomUUID().toString()
                localAccounts += LocalAccount(uid, email, password.hashCode())
                localSession.value = uid
                Result.success(uid)
            }
        }
    }

    suspend fun signIn(email: String, password: String): Result<String> {
        val currentAuth = auth
        return if (currentAuth != null) {
            runCatching { currentAuth.signInWithEmailAndPassword(email, password).await().user!!.uid }
        } else {
            val account = localAccounts.find { it.email == email && it.passwordHash == password.hashCode() }
            if (account != null) {
                localSession.value = account.uid
                Result.success(account.uid)
            } else {
                Result.failure(IllegalStateException("Correo o contraseña incorrectos"))
            }
        }
    }

    fun signOut() {
        auth?.signOut()
        localSession.value = null
    }

    suspend fun saveProfile(perfil: PerfilMedico) {
        val firestoreDb = firestore
        if (firestoreDb != null) {
            firestoreDb.collection(COLLECTION_PERFILES).document(perfil.uid).set(perfil).await()
        } else {
            localProfiles.value = localProfiles.value + (perfil.uid to perfil)
        }
    }

    fun profileFlow(uid: String): Flow<PerfilMedico?> {
        val firestoreDb = firestore
        return if (firestoreDb != null) {
            callbackFlow {
                val registration = firestoreDb.collection(COLLECTION_PERFILES).document(uid)
                    .addSnapshotListener { snapshot, _ ->
                        trySend(snapshot?.toObject(PerfilMedico::class.java))
                    }
                awaitClose { registration.remove() }
            }
        } else {
            localProfiles.map { it[uid] }
        }
    }

    suspend fun upsertContacto(uid: String, contacto: ContactoEmergencia) {
        val id = contacto.id.ifBlank { UUID.randomUUID().toString() }
        val withId = contacto.copy(id = id)
        val firestoreDb = firestore
        if (firestoreDb != null) {
            firestoreDb.collection(COLLECTION_CONTACTOS).document(uid)
                .collection(SUBCOLLECTION_ITEMS).document(id).set(withId).await()
        } else {
            val current = localContactos.value[uid].orEmpty()
            val updated = current.filterNot { it.id == id } + withId
            localContactos.value = localContactos.value + (uid to updated.sortedBy { it.prioridad })
        }
    }

    suspend fun deleteContacto(uid: String, contactoId: String) {
        val firestoreDb = firestore
        if (firestoreDb != null) {
            firestoreDb.collection(COLLECTION_CONTACTOS).document(uid)
                .collection(SUBCOLLECTION_ITEMS).document(contactoId).delete().await()
        } else {
            val current = localContactos.value[uid].orEmpty()
            localContactos.value = localContactos.value + (uid to current.filterNot { it.id == contactoId })
        }
    }

    fun contactosFlow(uid: String): Flow<List<ContactoEmergencia>> {
        val firestoreDb = firestore
        return if (firestoreDb != null) {
            callbackFlow {
                val registration = firestoreDb.collection(COLLECTION_CONTACTOS).document(uid)
                    .collection(SUBCOLLECTION_ITEMS)
                    .addSnapshotListener { snapshot, _ ->
                        val contactos = snapshot?.documents
                            ?.mapNotNull { it.toObject(ContactoEmergencia::class.java) }
                            ?.sortedBy { it.prioridad }
                            .orEmpty()
                        trySend(contactos)
                    }
                awaitClose { registration.remove() }
            }
        } else {
            localContactos.map { it[uid].orEmpty() }
        }
    }

    // Un solo token activo por usuario: si ya existe, lo reutiliza en vez de generar
    // uno nuevo cada vez que se abre la pantalla del QR.
    suspend fun ensureQrToken(uid: String): QrToken {
        val firestoreDb = firestore
        if (firestoreDb != null) {
            val existing = firestoreDb.collection(COLLECTION_QR)
                .whereEqualTo("usuarioId", uid)
                .whereEqualTo("activo", true)
                .limit(1)
                .get().await()
                .documents.firstOrNull()?.toObject(QrToken::class.java)
            if (existing != null) return existing

            val nuevo = QrToken(
                token = UUID.randomUUID().toString().replace("-", ""),
                usuarioId = uid,
                activo = true,
                createdAtMillis = System.currentTimeMillis()
            )
            firestoreDb.collection(COLLECTION_QR).document(nuevo.token).set(nuevo).await()
            return nuevo
        } else {
            localQrTokens.value[uid]?.let { return it }
            val nuevo = QrToken(
                token = UUID.randomUUID().toString().replace("-", ""),
                usuarioId = uid,
                activo = true,
                createdAtMillis = System.currentTimeMillis()
            )
            localQrTokens.value = localQrTokens.value + (uid to nuevo)
            return nuevo
        }
    }

    // Solo disponible contra Firebase real: no hay equivalente sensato para el
    // modo local en memoria, así que se rechaza explícitamente en ese caso.
    suspend fun signInWithGoogleIdToken(idToken: String): Result<String> {
        val currentAuth = auth
            ?: return Result.failure(IllegalStateException("Iniciar con Google requiere un proyecto Firebase configurado"))
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        return runCatching { currentAuth.signInWithCredential(credential).await().user!!.uid }
    }

    fun qrTokenFlow(uid: String): Flow<QrToken?> {
        val firestoreDb = firestore
        return if (firestoreDb != null) {
            callbackFlow {
                val registration = firestoreDb.collection(COLLECTION_QR)
                    .whereEqualTo("usuarioId", uid)
                    .whereEqualTo("activo", true)
                    .limit(1)
                    .addSnapshotListener { snapshot, _ ->
                        trySend(snapshot?.documents?.firstOrNull()?.toObject(QrToken::class.java))
                    }
                awaitClose { registration.remove() }
            }
        } else {
            localQrTokens.map { it[uid] }
        }
    }
}
