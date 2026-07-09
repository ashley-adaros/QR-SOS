package com.sosmoto.app.ui.screens.rutas

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sosmoto.app.data.ContactoEmergencia
import com.sosmoto.app.offline.NominaOfflineEntity
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json

@Composable
fun FichaOfflineDialog(entidad: NominaOfflineEntity, onDismiss: () -> Unit) {
    val contactos = runCatching {
        Json.decodeFromString<List<ContactoEmergencia>>(entidad.contactosJson)
    }.getOrDefault(emptyList())

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(entidad.nombreCompleto) },
        text = {
            Column {
                Text("RUT: ${entidad.rut}")
                Text(
                    "Tipo de sangre: ${entidad.tipoSangre}",
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(top = 6.dp)
                )
                if (entidad.condicionesCriticas.isNotBlank()) {
                    Text(
                        "Condiciones críticas: ${entidad.condicionesCriticas}",
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                if (entidad.medicamentosActuales.isNotBlank()) {
                    Text(
                        "Medicamentos: ${entidad.medicamentosActuales}",
                        modifier = Modifier.padding(top = 6.dp)
                    )
                }
                if (contactos.isNotEmpty()) {
                    Text(
                        "Contactos de emergencia",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                    contactos.forEach {
                        Text("${it.nombre} (${it.relacion}) — ${it.telefono}")
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Cerrar") } }
    )
}
