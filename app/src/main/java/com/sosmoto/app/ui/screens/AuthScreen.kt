package com.sosmoto.app.ui.screens

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.sosmoto.app.data.EmergencyProfileRepository
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(repository: EmergencyProfileRepository, onAuthenticated: (String) -> Unit) {
    var isRegistering by remember { mutableStateOf(true) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Filled.Warning,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(48.dp)
        )
        Text(
            text = "SOS Moto",
            style = MaterialTheme.typography.headlineSmall,
            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
        )
        Text(
            text = "Tu ficha de emergencia, lista para escanear.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(bottom = 28.dp)
        )

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            label = { Text("Correo") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            label = { Text("Contraseña") },
            singleLine = true,
            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
            trailingIcon = {
                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                    Icon(
                        if (passwordVisible) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                        contentDescription = if (passwordVisible) "Ocultar contraseña" else "Mostrar contraseña"
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
        )

        error?.let {
            Text(
                text = it,
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(top = 12.dp)
            )
        }

        Button(
            enabled = !loading && email.isNotBlank() && password.length >= 6,
            onClick = {
                loading = true
                error = null
                scope.launch {
                    val result = if (isRegistering) {
                        repository.signUp(email.trim(), password)
                    } else {
                        repository.signIn(email.trim(), password)
                    }
                    loading = false
                    result.onSuccess(onAuthenticated).onFailure { error = it.message }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 20.dp)
                .wrapContentHeight()
        ) {
            if (loading) {
                CircularProgressIndicator(modifier = Modifier.size(20.dp))
            } else {
                Text(if (isRegistering) "Crear cuenta" else "Ingresar")
            }
        }

        TextButton(onClick = { isRegistering = !isRegistering; error = null }) {
            Text(
                if (isRegistering) "¿Ya tienes cuenta? Ingresa"
                else "¿Primera vez? Crea tu cuenta"
            )
        }

        Text(
            "o",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(vertical = 4.dp)
        )

        OutlinedButton(
            enabled = !loading,
            onClick = {
                loading = true
                error = null
                scope.launch {
                    val result = signInWithGoogle(context, repository)
                    loading = false
                    result.onSuccess(onAuthenticated).onFailure { error = it.message }
                }
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Continuar con Google")
        }

        Text(
            "Hecho por Ash",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 24.dp)
        )
    }
}

private suspend fun signInWithGoogle(context: Context, repository: EmergencyProfileRepository): Result<String> {
    // El resource "default_web_client_id" solo existe una vez que se habilita el
    // proveedor de Google en el proyecto Firebase y se regenera google-services.json;
    // se busca por nombre (en vez de R.string directo) para que el módulo compile
    // aunque ese paso todavía no se haya hecho.
    val webClientIdRes = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
    if (webClientIdRes == 0) {
        return Result.failure(IllegalStateException("Iniciar con Google todavía no está habilitado en este proyecto"))
    }
    val webClientId = context.getString(webClientIdRes)

    val credentialManager = CredentialManager.create(context)

    // Primero se pide solo entre cuentas ya usadas antes con esta app: esa consulta
    // es mucho más rápida (no escanea todas las cuentas del teléfono). Si no hay
    // ninguna (primera vez), recién ahí se pide con el selector completo de cuentas.
    val rapida = intentarObtenerCredencial(credentialManager, context, webClientId, soloAutorizadas = true)
    val credential = rapida ?: intentarObtenerCredencial(credentialManager, context, webClientId, soloAutorizadas = false)
        ?: return Result.failure(IllegalStateException("No se encontró ninguna cuenta de Google en el teléfono"))

    return if (credential is CustomCredential && credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
        repository.signInWithGoogleIdToken(googleIdTokenCredential.idToken)
    } else {
        Result.failure(IllegalStateException("Credencial de Google no reconocida"))
    }
}

private suspend fun intentarObtenerCredencial(
    credentialManager: CredentialManager,
    context: Context,
    webClientId: String,
    soloAutorizadas: Boolean
) = try {
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(soloAutorizadas)
        .setServerClientId(webClientId)
        .build()
    val request = GetCredentialRequest.Builder().addCredentialOption(googleIdOption).build()
    credentialManager.getCredential(context, request).credential
} catch (e: Exception) {
    null
}
