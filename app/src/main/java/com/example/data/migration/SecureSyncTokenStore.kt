package com.example.data.migration

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.nio.charset.StandardCharsets
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Hardware-backed Android Keystore (AES-256-GCM) storage for the Hostinger Sanctum Bearer token
 * and non-secret sync preferences (`backend_mode`, `last_sync_at`, `api_base_url`).
 *
 * Security guarantees:
 * - Tokens are NEVER hardcoded in source code or written in plaintext to SharedPreferences.
 * - Uses a fresh random 12-byte GCM IV on every write (`iv:ciphertext` Base64 format).
 * - If Android Keystore is unavailable (e.g. local JVM unit tests or restricted OEM keystore),
 *   tokens remain strictly in volatile memory only and are never written unencrypted to disk.
 */
object SecureSyncTokenStore {

    private const val PREFS_NAME = "sandipani_secure_sync_prefs"
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "sandipani_hostinger_sanctum_aes_key"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    private const val PREF_ENC_TOKEN = "enc_sanctum_bearer_token"
    private const val PREF_BACKEND_MODE = "sync_backend_mode"
    private const val PREF_LAST_SYNC_AT = "sync_last_sync_at"
    private const val PREF_API_BASE_URL = "sync_api_base_url"

    @Volatile
    private var memoryFallbackToken: String? = null

    private fun getOrCreateKey(): SecretKey? = runCatching {
        val ks = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = ks.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return@runCatching existing

        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER).run {
            init(spec)
            generateKey()
        }
    }.getOrNull()

    private fun encrypt(plainText: String): String? = runCatching {
        val key = getOrCreateKey() ?: return@runCatching null
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val cipherBytes = cipher.doFinal(plainText.toByteArray(StandardCharsets.UTF_8))
        val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
        val ctB64 = Base64.encodeToString(cipherBytes, Base64.NO_WRAP)
        "$ivB64:$ctB64"
    }.getOrNull()

    private fun decrypt(encoded: String): String? = runCatching {
        val parts = encoded.split(":", limit = 2)
        if (parts.size != 2) return@runCatching null
        val key = getOrCreateKey() ?: return@runCatching null
        val iv = Base64.decode(parts[0], Base64.NO_WRAP)
        val ct = Base64.decode(parts[1], Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        String(cipher.doFinal(ct), StandardCharsets.UTF_8)
    }.getOrNull()

    fun saveToken(context: Context?, rawToken: String?) {
        val cleaned = rawToken?.trim()?.removePrefix("Bearer ")?.removePrefix("bearer ")?.trim()
            ?.takeIf { it.isNotEmpty() }
        memoryFallbackToken = cleaned
        val prefs = context?.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?: return
        if (cleaned == null) {
            prefs.edit().remove(PREF_ENC_TOKEN).apply()
            return
        }
        val encrypted = encrypt(cleaned)
        if (encrypted != null) {
            prefs.edit().putString(PREF_ENC_TOKEN, encrypted).apply()
        } else {
            // Never store plaintext token if Keystore encryption is unavailable.
            prefs.edit().remove(PREF_ENC_TOKEN).apply()
        }
    }

    fun loadToken(context: Context?): String? {
        memoryFallbackToken?.takeIf { it.isNotBlank() }?.let { return it }
        val prefs = context?.applicationContext?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?: return null
        val enc = prefs.getString(PREF_ENC_TOKEN, null)?.takeIf { it.isNotBlank() } ?: return null
        val decrypted = decrypt(enc)?.takeIf { it.isNotBlank() }
        if (decrypted != null) {
            memoryFallbackToken = decrypted
        }
        return decrypted
    }

    fun clearToken(context: Context?) {
        memoryFallbackToken = null
        context?.applicationContext
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.remove(PREF_ENC_TOKEN)
            ?.apply()
    }

    fun saveBackendMode(context: Context?, mode: SyncBackendMode) {
        context?.applicationContext
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(PREF_BACKEND_MODE, mode.wireValue)
            ?.apply()
    }

    fun loadBackendMode(context: Context?): SyncBackendMode {
        val raw = context?.applicationContext
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.getString(PREF_BACKEND_MODE, SyncBackendMode.FIREBASE.wireValue)
        return SyncBackendMode.fromWireValue(raw)
    }

    fun saveLastSyncAt(context: Context?, serverTime: String) {
        val cleaned = serverTime.trim()
        if (cleaned.isBlank()) return
        context?.applicationContext
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(PREF_LAST_SYNC_AT, cleaned)
            ?.apply()
    }

    fun loadLastSyncAt(context: Context?): String =
        context?.applicationContext
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.getString(PREF_LAST_SYNC_AT, "")
            .orEmpty()

    fun saveApiBaseUrl(context: Context?, normalizedUrl: String) {
        context?.applicationContext
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.edit()
            ?.putString(PREF_API_BASE_URL, normalizedUrl.trim().trimEnd('/'))
            ?.apply()
    }

    fun loadApiBaseUrl(context: Context?): String =
        context?.applicationContext
            ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            ?.getString(PREF_API_BASE_URL, "")
            .orEmpty()
}
