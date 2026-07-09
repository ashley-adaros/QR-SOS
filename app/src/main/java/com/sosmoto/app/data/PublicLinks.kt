package com.sosmoto.app.data

// Reemplazar por el dominio real una vez creado el sitio de Firebase Hosting
// (ver web/README) — el QR impreso codifica esta URL completa, no solo el token.
object PublicLinks {
    private const val BASE_URL = "https://sosmoto-app-6e0ee.web.app/e"

    fun urlForToken(token: String): String = "$BASE_URL?token=$token"
}
