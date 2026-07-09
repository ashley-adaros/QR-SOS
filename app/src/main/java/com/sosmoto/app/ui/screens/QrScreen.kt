package com.sosmoto.app.ui.screens

import android.content.Intent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.sosmoto.app.data.EmergencyProfileRepository
import com.sosmoto.app.data.PublicLinks
import com.sosmoto.app.qr.QrCodeGenerator

@Composable
fun QrScreen(uid: String, repository: EmergencyProfileRepository) {
    var url by remember { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    LaunchedEffect(uid) {
        val qrToken = repository.ensureQrToken(uid)
        url = PublicLinks.urlForToken(qrToken.token)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("Tu QR de emergencia", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Pégalo en el casco y en el carenado de la moto, en una zona visible.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp, bottom = 24.dp)
        )

        val currentUrl = url
        if (currentUrl == null) {
            CircularProgressIndicator()
        } else {
            val bitmap = remember(currentUrl) { QrCodeGenerator.generate(currentUrl) }
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.padding(bottom = 20.dp)
            ) {
                Image(
                    painter = BitmapPainter(bitmap.asImageBitmap()),
                    contentDescription = "Código QR de emergencia",
                    modifier = Modifier
                        .padding(20.dp)
                        .size(240.dp)
                )
            }

            Text(
                currentUrl,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = {
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, currentUrl)
                    }
                    context.startActivity(Intent.createChooser(intent, "Compartir enlace de emergencia"))
                },
                modifier = Modifier.padding(top = 20.dp)
            ) {
                Text("Compartir enlace")
            }
        }
    }
}
