package com.sosmoto.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sosmoto.app.data.EmergencyProfileRepository
import com.sosmoto.app.data.PerfilMedico
import kotlinx.coroutines.launch

private val TIPOS_SANGRE = listOf("O+", "O-", "A+", "A-", "B+", "B-", "AB+", "AB-")

// El perfil viaja como parámetro (cargado una sola vez en HomeScreen, que no se
// destruye al cambiar de pestaña) en vez de suscribirse acá: así la ficha ya
// guardada no desaparece cada vez que el usuario vuelve a esta pestaña.
@Composable
fun PerfilScreen(uid: String, perfil: PerfilMedico?, repository: EmergencyProfileRepository) {
    // "editando" solo lo controlan las acciones del usuario (botón Editar,
    // guardar, cancelar) — nunca un valor recordado de una sola vez, para que
    // no quede pegado en modo formulario si "perfil" llega recién después de
    // la primera composición (carga inicial del listener de Firestore).
    var editando by remember { mutableStateOf(false) }

    if (!editando && perfil != null) {
        PerfilVista(perfil = perfil, onEditar = { editando = true })
    } else {
        PerfilFormulario(
            uid = uid,
            perfilActual = perfil,
            repository = repository,
            onGuardado = { editando = false },
            onCancelar = { if (perfil != null) editando = false }
        )
    }
}

@Composable
private fun PerfilVista(perfil: PerfilMedico, onEditar: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        // Título y botón van en filas separadas (no una junto al otro) para que
        // el ancho del botón nunca se aplaste en pantallas angostas — eso hacía
        // que el texto "Editar" se viera partido letra por letra en vertical.
        Text(
            "Tu ficha de emergencia",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedButton(
            onClick = onEditar,
            modifier = Modifier.padding(top = 10.dp)
        ) {
            Icon(Icons.Filled.Edit, contentDescription = null)
            Spacer(modifier = Modifier.width(6.dp))
            Text("Editar")
        }
        Text(
            "Esto es lo que verá cualquier persona que escanee tu QR ante un accidente.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 12.dp, bottom = 20.dp)
        )

        CampoVista("Nombre completo", perfil.nombreCompleto)
        CampoVista("RUT", perfil.rut)
        CampoVista("Tipo de sangre", perfil.tipoSangre)
        CampoVista(
            "Condiciones médicas críticas",
            perfil.condicionesCriticas.ifBlank { "Ninguna registrada" }
        )
        CampoVista(
            "Medicamentos actuales",
            perfil.medicamentosActuales.ifBlank { "Ninguno registrado" }
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier.fillMaxWidth().padding(top = 16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Visible en el QR público", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (perfil.consentimientoVisibilidadPublica) {
                        "Activado: quien escanee tu QR verá esta ficha."
                    } else {
                        "Desactivado: quien escanee tu QR no verá ningún dato médico."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CampoVista(etiqueta: String, valor: String) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 14.dp)) {
        Text(
            etiqueta,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(valor, style = MaterialTheme.typography.bodyLarge)
    }
}

@Composable
private fun PerfilFormulario(
    uid: String,
    perfilActual: PerfilMedico?,
    repository: EmergencyProfileRepository,
    onGuardado: () -> Unit,
    onCancelar: () -> Unit
) {
    var nombreCompleto by remember { mutableStateOf(perfilActual?.nombreCompleto.orEmpty()) }
    var rut by remember { mutableStateOf(perfilActual?.rut.orEmpty()) }
    var tipoSangre by remember {
        mutableStateOf(perfilActual?.tipoSangre?.ifBlank { null } ?: TIPOS_SANGRE.first())
    }
    var condicionesCriticas by remember { mutableStateOf(perfilActual?.condicionesCriticas.orEmpty()) }
    var medicamentosActuales by remember { mutableStateOf(perfilActual?.medicamentosActuales.orEmpty()) }
    var consentimiento by remember { mutableStateOf(perfilActual?.consentimientoVisibilidadPublica ?: false) }
    var guardando by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(20.dp)
    ) {
        Text("Tu ficha de emergencia", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Esto es lo que verá cualquier persona que escanee tu QR ante un accidente.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 20.dp)
        )

        OutlinedTextField(
            value = nombreCompleto,
            onValueChange = { nombreCompleto = it },
            label = { Text("Nombre completo") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = rut,
            onValueChange = { rut = it },
            label = { Text("RUT") },
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
        )

        Text(
            "Tipo de sangre",
            style = MaterialTheme.typography.labelLarge,
            modifier = Modifier.padding(top = 14.dp, bottom = 6.dp)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
        ) {
            TIPOS_SANGRE.forEach { opcion ->
                FilterChip(
                    selected = tipoSangre == opcion,
                    onClick = { tipoSangre = opcion },
                    label = { Text(opcion) },
                    modifier = Modifier.padding(end = 8.dp)
                )
            }
        }

        OutlinedTextField(
            value = condicionesCriticas,
            onValueChange = { condicionesCriticas = it },
            label = { Text("Condiciones médicas críticas (alergias, enfermedades)") },
            minLines = 3,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
        )
        OutlinedTextField(
            value = medicamentosActuales,
            onValueChange = { medicamentosActuales = it },
            label = { Text("Medicamentos actuales (opcional)") },
            minLines = 2,
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
        )

        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 16.dp)
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.padding(end = 12.dp)) {
                    Text("Visible en el QR público", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "Sin esto activado, quien escanee tu QR no verá ningún dato médico.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = consentimiento, onCheckedChange = { consentimiento = it })
            }
        }

        Row(modifier = Modifier.fillMaxWidth().padding(top = 20.dp)) {
            if (perfilActual != null) {
                OutlinedButton(
                    onClick = onCancelar,
                    modifier = Modifier.weight(1f).padding(end = 8.dp)
                ) { Text("Cancelar") }
            }
            Button(
                enabled = !guardando && nombreCompleto.isNotBlank() && rut.isNotBlank(),
                onClick = {
                    guardando = true
                    scope.launch {
                        repository.saveProfile(
                            PerfilMedico(
                                uid = uid,
                                nombreCompleto = nombreCompleto.trim(),
                                rut = rut.trim(),
                                tipoSangre = tipoSangre,
                                condicionesCriticas = condicionesCriticas.trim(),
                                medicamentosActuales = medicamentosActuales.trim(),
                                consentimientoVisibilidadPublica = consentimiento,
                                updatedAtMillis = System.currentTimeMillis()
                            )
                        )
                        guardando = false
                        onGuardado()
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(if (guardando) "Guardando…" else "Guardar")
            }
        }
    }
}
