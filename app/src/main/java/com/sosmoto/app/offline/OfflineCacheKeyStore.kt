package com.sosmoto.app.offline

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

// La contraseña de SQLCipher se genera una sola vez y queda cifrada en reposo con
// una clave que nunca sale del Android Keystore (hardware-backed cuando el
// dispositivo lo soporta) — ver la advertencia de Aquí Estoy sobre no usar
// EncryptedSharedPreferences/EncryptedFile (deprecados desde security-crypto
// 1.1.0-alpha07); acá se usa el Keystore directamente en su lugar.
object OfflineCacheKeyStore {
    private const val KEYSTORE_ALIAS = "sosmoto_offline_db_key"
    private const val PREFS_NAME = "sosmoto_offline_cache_prefs"
    private const val PREF_BLOB = "encrypted_passphrase"
    private const val IV_SIZE_BYTES = 12

    fun getOrCreatePassphrase(context: Context): ByteArray {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val keystoreKey = getOrCreateKeystoreKey()

        val existing = prefs.getString(PREF_BLOB, null)
        if (existing != null) {
            return decrypt(keystoreKey, Base64.decode(existing, Base64.NO_WRAP))
        }

        val passphrase = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val encrypted = encrypt(keystoreKey, passphrase)
        prefs.edit().putString(PREF_BLOB, Base64.encodeToString(encrypted, Base64.NO_WRAP)).apply()
        return passphrase
    }

    private fun getOrCreateKeystoreKey(): SecretKey {
        val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keyStore.getKey(KEYSTORE_ALIAS, null) as? SecretKey)?.let { return it }

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        val spec = KeyGenParameterSpec.Builder(
            KEYSTORE_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    private fun encrypt(key: SecretKey, plain: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        return cipher.iv + cipher.doFinal(plain)
    }

    private fun decrypt(key: SecretKey, blob: ByteArray): ByteArray {
        val iv = blob.copyOfRange(0, IV_SIZE_BYTES)
        val ciphertext = blob.copyOfRange(IV_SIZE_BYTES, blob.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext)
    }
}
