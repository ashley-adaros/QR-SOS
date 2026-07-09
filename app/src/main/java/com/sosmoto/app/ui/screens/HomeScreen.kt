package com.sosmoto.app.ui.screens

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ContactPhone
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QrCode
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import com.sosmoto.app.data.EmergencyProfileRepository
import com.sosmoto.app.data.RutaRepository
import com.sosmoto.app.ui.screens.rutas.NominaScreen
import com.sosmoto.app.ui.screens.rutas.RutasListScreen

private enum class HomeTab(val label: String) { PERFIL("Ficha"), CONTACTOS("Contactos"), RUTAS("Rutas"), QR("Mi QR") }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(uid: String, repository: EmergencyProfileRepository, onSignOut: () -> Unit) {
    var selected by remember { mutableIntStateOf(0) }
    val tabs = HomeTab.entries
    val context = LocalContext.current
    val rutaRepository = remember { RutaRepository(context, repository) }
    var rutaSeleccionadaId by remember { mutableStateOf<String?>(null) }

    // Vive acá (no dentro de PerfilScreen) para que sobreviva al cambiar de
    // pestaña: antes, cada visita a "Ficha" recreaba la suscripción desde cero
    // y la ficha ya guardada aparecía en blanco por un instante o más.
    val perfil by repository.profileFlow(uid).collectAsState(initial = null)

    // Failsafe del ciclo de vida de privacidad: si el Jefe de Ruta nunca marcó una
    // ruta como finalizada, esto purga su nómina local al vencer el plazo aunque
    // el dispositivo haya seguido sin conexión.
    LaunchedEffect(Unit) { rutaRepository.purgarNominasVencidas() }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("SOS Moto") },
                actions = {
                    IconButton(onClick = { repository.signOut(); onSignOut() }) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = "Cerrar sesión")
                    }
                }
            )
        },
        bottomBar = {
            NavigationBar {
                tabs.forEachIndexed { index, tab ->
                    NavigationBarItem(
                        selected = selected == index,
                        onClick = { selected = index; rutaSeleccionadaId = null },
                        icon = {
                            Icon(
                                imageVector = when (tab) {
                                    HomeTab.PERFIL -> Icons.Filled.Person
                                    HomeTab.CONTACTOS -> Icons.Filled.ContactPhone
                                    HomeTab.RUTAS -> Icons.Filled.Route
                                    HomeTab.QR -> Icons.Filled.QrCode
                                },
                                contentDescription = tab.label
                            )
                        },
                        label = { Text(tab.label) }
                    )
                }
            }
        }
    ) { padding ->
        Box(modifier = Modifier.padding(padding)) {
            when (tabs[selected]) {
                HomeTab.PERFIL -> PerfilScreen(uid, perfil, repository)
                HomeTab.CONTACTOS -> ContactosScreen(uid, repository)
                HomeTab.QR -> QrScreen(uid, repository)
                HomeTab.RUTAS -> {
                    val rutaId = rutaSeleccionadaId
                    if (rutaId == null) {
                        RutasListScreen(
                            uid = uid,
                            repository = rutaRepository,
                            onRutaSelected = { rutaSeleccionadaId = it }
                        )
                    } else {
                        NominaScreen(
                            rutaId = rutaId,
                            repository = rutaRepository,
                            onBack = { rutaSeleccionadaId = null }
                        )
                    }
                }
            }
        }
    }
}
