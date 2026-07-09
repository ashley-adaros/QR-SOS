package com.sosmoto.app.ui.screens.rutas

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions
import com.sosmoto.app.data.Ruta
import com.sosmoto.app.data.RutaParticipante
import com.sosmoto.app.data.RutaRepository
import com.sosmoto.app.offline.NominaOfflineEntity
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NominaScreen(rutaId: String, repository: RutaRepository, onBack: () -> Unit) {
    val ruta by repository.rutaFlow(rutaId).collectAsState(initial = null)
    val participantes by repository.participantesFlow(rutaId).collectAsState(initial = emptyList())
    val nominaOffline by repository.nominaOfflineFlow(rutaId).collectAsState(initial = emptyList())
    var errorEscaneo by remember { mutableStateOf<String?>(null) }
    var tokenManual by remember { mutableStateOf("") }
    var participanteSeleccionado by remember { mutableStateOf<NominaOfflineEntity?>(null) }
    val scope = rememberCoroutineScope()

    val scanLauncher = rememberLauncherForActivityResult(ScanContract()) { result ->
        val token = result.contents ?: return@rememberLauncherForActivityResult
        scope.launch {
            repository.escanearParticipante(rutaId, token)
                .onFailure { errorEscaneo = it.message }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(ruta?.nombre ?: "Ruta") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Volver")
                    }
                }
            )
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding).padding(horizontal = 20.dp)) {
            val estadoActual = ruta?.estado
            Text(
                estadoTexto(estadoActual),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(top = 12.dp, bottom = 8.dp)
            )

            if (estadoActual == Ruta.ESTADO_PLANIFICADA) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = tokenManual,
                        onValueChange = { tokenManual = it },
                        label = { Text("Código manual") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = {
                        scope.launch {
                            repository.escanearParticipante(rutaId, tokenManual.trim())
                                .onSuccess { tokenManual = "" }
                                .onFailure { errorEscaneo = it.message }
                        }
                    }) { Text("Agregar") }
                }
                OutlinedButton(
                    onClick = {
                        scanLauncher.launch(
                            ScanOptions()
                                .setDesiredBarcodeFormats(ScanOptions.QR_CODE)
                                .setPrompt("Escanea el QR del piloto")
                                .setBeepEnabled(true)
                        )
                    },
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                ) {
                    Icon(Icons.Filled.QrCodeScanner, contentDescription = null)
                    Text(" Escanear QR", modifier = Modifier.padding(start = 6.dp))
                }
                Button(
                    onClick = { scope.launch { repository.iniciarRuta(rutaId) } },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                ) { Text("Iniciar ruta") }
            }

            if (estadoActual == Ruta.ESTADO_EN_CURSO) {
                Button(
                    onClick = { scope.launch { repository.finalizarRuta(rutaId) } },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                ) { Text("Finalizar ruta") }
            }

            errorEscaneo?.let {
                Text(it, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(bottom = 8.dp))
            }

            Text("Nómina (${participantes.size})", style = MaterialTheme.typography.titleMedium)
            LazyColumn(modifier = Modifier.fillMaxSize().padding(top = 8.dp)) {
                items(participantes, key = { it.id }) { participante ->
                    val cacheado = nominaOffline.find { it.usuarioId == participante.usuarioId }
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                            .clickable(enabled = estadoActual == Ruta.ESTADO_EN_CURSO && cacheado != null) {
                                participanteSeleccionado = cacheado
                            }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text(participante.nombreCompleto, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    rolTexto(participante.rolEnRuta),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (estadoActual == Ruta.ESTADO_EN_CURSO) {
                                Text(
                                    if (cacheado != null) "Disponible offline" else "Sin datos médicos",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (cacheado != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    participanteSeleccionado?.let { entidad ->
        FichaOfflineDialog(entidad = entidad, onDismiss = { participanteSeleccionado = null })
    }
}

private fun estadoTexto(estado: String?): String = when (estado) {
    Ruta.ESTADO_PLANIFICADA -> "Planificada — escanea a los asistentes antes de salir"
    Ruta.ESTADO_EN_CURSO -> "En curso — nómina disponible sin conexión"
    Ruta.ESTADO_FINALIZADA -> "Finalizada — la nómina local fue borrada"
    else -> ""
}

private fun rolTexto(rol: String): String =
    if (rol == RutaParticipante.ROL_JEFE_RUTA) "Jefe de ruta" else "Piloto"
