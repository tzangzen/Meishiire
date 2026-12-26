package com.tzangzen.meishiire

import android.app.KeyguardManager
import android.content.Context
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import kotlinx.coroutines.delay

object BiometricLockManager {
    private const val PREF_NAME = "meishiire_security_prefs"
    private const val KEY_BIOMETRIC_ENABLED = "key_biometric_lock_enabled"
    private const val KEY_BIOMETRIC_TIMEOUT_SECONDS = "key_biometric_timeout_seconds"

    const val TIMEOUT_IMMEDIATELY = 0
    const val TIMEOUT_1_MINUTE = 60
    const val TIMEOUT_5_MINUTES = 300
    const val TIMEOUT_15_MINUTES = 900
    const val TIMEOUT_1_HOUR = 3600

    val TIMEOUT_OPTIONS = listOf(
        TIMEOUT_IMMEDIATELY,
        TIMEOUT_1_MINUTE,
        TIMEOUT_5_MINUTES,
        TIMEOUT_15_MINUTES,
        TIMEOUT_1_HOUR
    )

    @Volatile
    var isSessionUnlocked: Boolean = false

    @Volatile
    var lastBackgroundTimestamp: Long = 0L

    @Volatile
    var isAuthenticating: Boolean = false

    fun isBiometricLockEnabled(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_BIOMETRIC_ENABLED, false)
    }

    fun setBiometricLockEnabled(context: Context, enabled: Boolean) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_BIOMETRIC_ENABLED, enabled).apply()
        if (enabled) {
            isSessionUnlocked = true
            if (!prefs.contains(KEY_BIOMETRIC_TIMEOUT_SECONDS)) {
                setBiometricTimeoutSeconds(context, TIMEOUT_1_MINUTE)
            }
        } else {
            isSessionUnlocked = false
        }
    }
    fun getBiometricTimeoutSeconds(context: Context): Int {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        if (!prefs.contains(KEY_BIOMETRIC_TIMEOUT_SECONDS) && isBiometricLockEnabled(context)) {
            prefs.edit().putInt(KEY_BIOMETRIC_TIMEOUT_SECONDS, TIMEOUT_1_MINUTE).apply()
            return TIMEOUT_1_MINUTE
        }
        return prefs.getInt(KEY_BIOMETRIC_TIMEOUT_SECONDS, TIMEOUT_1_MINUTE)
    }

    fun setBiometricTimeoutSeconds(context: Context, seconds: Int) {
        val prefs = context.getSharedPreferences(PREF_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt(KEY_BIOMETRIC_TIMEOUT_SECONDS, seconds).apply()
    }

    fun isDeviceProtected(context: Context): Boolean {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isKeyguardSecure = km?.isDeviceSecure == true
        val bm = BiometricManager.from(context)
        val canAuth = bm.canAuthenticate(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
        return isKeyguardSecure || canAuth == BiometricManager.BIOMETRIC_SUCCESS
    }

    fun shouldAuthenticate(context: Context): Boolean {
        if (!isBiometricLockEnabled(context)) {
            return false
        }
        if (!isDeviceProtected(context)) {
            setBiometricLockEnabled(context, false)
            isSessionUnlocked = true
            return false
        }
        if (!isSessionUnlocked) {
            return true
        }
        val timeoutSeconds = getBiometricTimeoutSeconds(context)
        if (timeoutSeconds == TIMEOUT_IMMEDIATELY) {
            return true
        }
        if (lastBackgroundTimestamp > 0L) {
            val elapsedSeconds = (System.currentTimeMillis() - lastBackgroundTimestamp) / 1000
            if (elapsedSeconds >= timeoutSeconds) {
                isSessionUnlocked = false
                return true
            }
        }
        return false
    }

    fun getTimeoutLabel(context: Context, seconds: Int): String {
        return when (seconds) {
            TIMEOUT_IMMEDIATELY -> context.getString(R.string.biometric_timeout_immediately)
            TIMEOUT_1_MINUTE -> context.getString(R.string.biometric_timeout_1m)
            TIMEOUT_5_MINUTES -> context.getString(R.string.biometric_timeout_5m)
            TIMEOUT_15_MINUTES -> context.getString(R.string.biometric_timeout_15m)
            TIMEOUT_1_HOUR -> context.getString(R.string.biometric_timeout_1h)
            else -> context.getString(R.string.biometric_timeout_1m)
        }
    }

    suspend fun awaitUnlock(context: Context) {
        while (isBiometricLockEnabled(context) && !isSessionUnlocked) {
            delay(200)
        }
    }

    fun canAuthenticate(context: Context): Int {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as? KeyguardManager
        val isKeyguardSecure = km?.isDeviceSecure == true
        val biometricManager = BiometricManager.from(context)
        val status = biometricManager.canAuthenticate(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)

        if (isKeyguardSecure && (status == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ||
                                status == BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ||
                                status == BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE)) {
            return BiometricManager.BIOMETRIC_SUCCESS
        }
        return status
    }
}
