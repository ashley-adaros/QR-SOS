package com.sosmoto.app.ui.screens.rutas

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.sosmoto.app.data.Ruta
import com.sosmoto.app.data.RutaRepository
import kotlinx.coroutines.launch

@Composable
fun RutasListScreen(
    uid: String,
    repository: RutaRepository,
    onRutaSelected: (String) -> Unit
) {
    val rutas by repository.misRutasFlow(uid).collectAsState(initial = emptyList())
    var mostrarDialogo by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(onClick = { mostrarDialogo = true }) {
                Icon(Icons.Filled.Add, contentDescription = "Crear ruta")
            }
        }
    ) { padding ->
        if (rutas.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(padding),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "Aún no creas ninguna ruta.",
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            LazyColumn(
                contentPadding = padding,
                modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 8.dp)
            ) {
                items(rutas, key = { it.id }) { ruta ->
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp)
                            .clickable { onRutaSelected(ruta.id) }
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(ruta.nombre, style = MaterialTheme.typography.titleMedium)
                                EstadoChip(ruta.estado)
                            }
                            Text(
                                "Toca para ver la nómina",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    if (mostrarDialogo) {
        CrearRutaDialog(
            onDismiss = { mostrarDialogo = false },
            onCrear = { nombre, limiteHoras ->
                scope.launch {
                    val ruta = repository.crearRuta(uid, nombre, limiteHoras)
                    mostrarDialogo = false
                    onRutaSelected(ruta.id)
                }
            }
        )
    }
}

@Composable
private fun EstadoChip(estado: String) {
    val (texto, color) = when (estado) {
        Ruta.ESTADO_PLANIFICADA -> "Planificada" to MaterialTheme.colorScheme.onSurfaceVariant
        Ruta.ESTADO_EN_CURSO -> "En curso" to MaterialTheme.colorScheme.primary
        Ruta.ESTADO_FINALIZADA -> "Finalizada" to MaterialTheme.colorScheme.onSurfaceVariant
        else -> estado to MaterialTheme.colorScheme.error
    }
    Text(texto, style = MaterialTheme.typography.labelLarge, color = color)
}

@Composable
private fun CrearRutaDialog(onDismiss: () -> Unit, onCrear: (String, Int) -> Unit) {
    var nombre by remember { mutableStateOf("") }
    var limiteHoras by remember { mutableIntStateOf(24) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nueva ruta") },
        text = {
            Column {
                OutlinedTextField(
                    value = nombre,
                    onValueChange = { nombre = it },
                    label = { Text("Nombre de la ruta") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = limiteHoras.toString(),
                    onValueChange = { limiteHoras = it.toIntOrNull() ?: limiteHoras },
                    label = { Text("Límite offline (horas)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                )
            }
        },
        confirmButton = {
            TextButton(enabled = nombre.isNotBlank(), onClick = { onCrear(nombre.trim(), limiteHoras) }) {
                Text("Crear")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
