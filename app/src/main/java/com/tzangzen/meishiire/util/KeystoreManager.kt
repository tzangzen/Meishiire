package com.tzangzen.meishiire.util

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import com.tzangzen.meishiire.ExternalProviders
import java.security.KeyStore
import java.util.Arrays
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

object KeystoreManager {

    data class StoreNames(
        val prefsName: String,
        val encKey: String,
        val ivKey: String,
        val maskedKey: String,
        val alias: String
    )

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "meishiire_gemini_api_key_alias"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_LENGTH = 128
    private const val PREFS_NAME = "secure_gemini_prefs"
    private const val SHARED_AI_PREFS_NAME = "secure_ai_prefs"

    private const val KEY_ENCRYPTED_DATA = "enc_gemini_key"
    private const val KEY_IV = "iv_gemini_key"
    private const val KEY_MASKED_HINT = "masked_gemini_key"

    fun storeNames(provider: String): StoreNames = when (provider) {
        ExternalProviders.GEMINI -> StoreNames(
            prefsName = PREFS_NAME,
            encKey = KEY_ENCRYPTED_DATA,
            ivKey = KEY_IV,
            maskedKey = KEY_MASKED_HINT,
            alias = KEY_ALIAS
        )
        ExternalProviders.ANTHROPIC, ExternalProviders.OPENAI_COMPAT -> StoreNames(
            prefsName = SHARED_AI_PREFS_NAME,
            encKey = "enc_${provider}_key",
            ivKey = "iv_${provider}_key",
            maskedKey = "masked_${provider}_key",
            alias = "meishiire_${provider}_api_key_alias"
        )
        else -> throw IllegalArgumentException("Unknown external provider: $provider")
    }

    private fun getOrCreateSecretKey(alias: String): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existingKey = keyStore.getKey(alias, null) as? SecretKey
        if (existingKey != null) {
            return existingKey
        }

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val keyGenSpec = KeyGenParameterSpec.Builder(
            alias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()

        keyGenerator.init(keyGenSpec)
        return keyGenerator.generateKey()
    }

    /**
     * Encrypt and save the API key.
     * Clears the in-memory byte array immediately; never logs plaintext.
     */
    fun saveApiKey(
        context: Context,
        rawKey: String,
        provider: String = ExternalProviders.GEMINI
    ): Boolean {
        val names = storeNames(provider)
        if (rawKey.isBlank()) return false
        val trimmedKey = rawKey.trim()
        val plainBytes = trimmedKey.toByteArray(Charsets.UTF_8)
        return try {
            val secretKey = getOrCreateSecretKey(names.alias)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, secretKey)
            val iv = cipher.iv
            val encryptedBytes = cipher.doFinal(plainBytes)

            val encBase64 = Base64.encodeToString(encryptedBytes, Base64.NO_WRAP)
            val ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP)

            // Keep only the last 4 chars for UI display; never store full plaintext
            val last4 = if (trimmedKey.length > 4) trimmedKey.takeLast(4) else trimmedKey

            val prefs = context.getSharedPreferences(names.prefsName, Context.MODE_PRIVATE)
            prefs.edit()
                .putString(names.encKey, encBase64)
                .putString(names.ivKey, ivBase64)
                .putString(names.maskedKey, last4)
                .apply()
            true
        } catch (e: Exception) {
            false
        } finally {
            Arrays.fill(plainBytes, 0.toByte())
        }
    }

    /**
     * Return masked last 4 chars for display (e.g. "•••••••• 7k9Q")
     */
    fun getMaskedApiKey(
        context: Context,
        provider: String = ExternalProviders.GEMINI
    ): String? {
        val names = storeNames(provider)
        val prefs = context.getSharedPreferences(names.prefsName, Context.MODE_PRIVATE)
        val last4 = prefs.getString(names.maskedKey, null) ?: return null
        return "•••••••• $last4"
    }

    /**
     * Check whether an API key is saved
     */
    fun hasApiKey(
        context: Context,
        provider: String = ExternalProviders.GEMINI
    ): Boolean {
        val names = storeNames(provider)
        val prefs = context.getSharedPreferences(names.prefsName, Context.MODE_PRIVATE)
        return prefs.contains(names.encKey) && prefs.contains(names.ivKey)
    }

    /**
     * Read and decrypt the plaintext API key for transient caller use (caller should clear from memory after use)
     */
    fun getDecryptedApiKey(
        context: Context,
        provider: String = ExternalProviders.GEMINI
    ): String? {
        val names = storeNames(provider)
        val prefs = context.getSharedPreferences(names.prefsName, Context.MODE_PRIVATE)
        val encBase64 = prefs.getString(names.encKey, null) ?: return null
        val ivBase64 = prefs.getString(names.ivKey, null) ?: return null

        return try {
            val encryptedBytes = Base64.decode(encBase64, Base64.NO_WRAP)
            val iv = Base64.decode(ivBase64, Base64.NO_WRAP)

            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val secretKey = keyStore.getKey(names.alias, null) as? SecretKey ?: return null

            val cipher = Cipher.getInstance(TRANSFORMATION)
            val spec = GCMParameterSpec(GCM_TAG_LENGTH, iv)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, spec)

            val decryptedBytes = cipher.doFinal(encryptedBytes)
            val result = String(decryptedBytes, Charsets.UTF_8)
            Arrays.fill(decryptedBytes, 0.toByte())
            result
        } catch (e: Exception) {
            null
        }
    }

    /**
     * Delete the saved key and remove its Keystore alias
     */
    fun deleteApiKey(
        context: Context,
        provider: String = ExternalProviders.GEMINI
    ) {
        val names = storeNames(provider)
        val prefs = context.getSharedPreferences(names.prefsName, Context.MODE_PRIVATE)
        if (provider == ExternalProviders.GEMINI) {
            prefs.edit().clear().apply()
        } else {
            prefs.edit()
                .remove(names.encKey)
                .remove(names.ivKey)
                .remove(names.maskedKey)
                .apply()
        }

        try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            if (keyStore.containsAlias(names.alias)) {
                keyStore.deleteEntry(names.alias)
            }
        } catch (_: Exception) {}
    }
}
