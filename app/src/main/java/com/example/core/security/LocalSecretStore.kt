package com.example.core.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Local secret storage contract for sensitive user-supplied API keys.
 * Room database tables store only opaque [secretKeyRef] pointers, never plaintext secrets.
 */
interface LocalSecretStore {
    fun saveSecret(secretRef: String, plainText: String)
    fun readSecret(secretRef: String): String?
    fun deleteSecret(secretRef: String)
    fun readMaskedSecret(secretRef: String): String
}

/**
 * Encrypts sensitive API keys using AES-256-GCM backed by Android Keystore.
 * Falls back cleanly to in-memory test isolation only when AndroidKeyStore is absent (e.g., pure JVM tests).
 */
class AndroidKeystoreSecretStore(context: Context) : LocalSecretStore {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val testFallbackCache = mutableMapOf<String, String>()

    override fun saveSecret(secretRef: String, plainText: String) {
        if (plainText.isBlank()) {
            deleteSecret(secretRef)
            return
        }
        val encrypted = encryptOrNull(plainText)
        if (encrypted != null) {
            prefs.edit().putString(secretRef, encrypted).apply()
        } else {
            // Non-Keystore JVM unit test environment fallback (kept in memory only)
            testFallbackCache[secretRef] = plainText
        }
    }

    override fun readSecret(secretRef: String): String? {
        val stored = prefs.getString(secretRef, null)
        if (stored != null) {
            return decryptOrNull(stored)
        }
        return testFallbackCache[secretRef]
    }

    override fun deleteSecret(secretRef: String) {
        prefs.edit().remove(secretRef).apply()
        testFallbackCache.remove(secretRef)
    }

    override fun readMaskedSecret(secretRef: String): String {
        val secret = readSecret(secretRef).orEmpty()
        return maskSecret(secret)
    }

    private fun getOrCreateKey(): SecretKey? {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
            if (existing != null) return existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        } catch (_: Exception) {
            null
        }
    }

    private fun encryptOrNull(plainText: String): String? {
        val key = getOrCreateKey() ?: return null
        return try {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            val combined = ByteArray(1 + iv.size + cipherBytes.size)
            combined[0] = iv.size.toByte()
            System.arraycopy(iv, 0, combined, 1, iv.size)
            System.arraycopy(cipherBytes, 0, combined, 1 + iv.size, cipherBytes.size)
            Base64.encodeToString(combined, Base64.NO_WRAP)
        } catch (_: Exception) {
            null
        }
    }

    private fun decryptOrNull(encoded: String): String? {
        val key = getOrCreateKey() ?: return null
        return try {
            val combined = Base64.decode(encoded, Base64.NO_WRAP)
            if (combined.size < 2) return null
            val ivSize = combined[0].toInt() and 0xFF
            if (combined.size <= 1 + ivSize) return null
            val iv = combined.copyOfRange(1, 1 + ivSize)
            val cipherBytes = combined.copyOfRange(1 + ivSize, combined.size)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        private const val PREFS_NAME = "dayos_encrypted_secrets"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val KEY_ALIAS = "dayos_secret_master_key_v1"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
        private const val GCM_TAG_BITS = 128

        fun maskSecret(raw: String): String {
            if (raw.isBlank()) return ""
            if (raw.startsWith("local-")) return raw
            if (raw.length <= 8) return "••••••••"
            return "${raw.take(6)}••••••••${raw.takeLast(4)}"
        }
    }
}
