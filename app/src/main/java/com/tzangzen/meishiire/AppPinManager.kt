package com.tzangzen.meishiire

import android.content.Context
import android.os.SystemClock
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey

interface PinClockProvider {
    fun elapsedRealtimeMs(): Long
    fun currentTimeMillis(): Long
}

class SystemPinClockProvider : PinClockProvider {
    override fun elapsedRealtimeMs(): Long = SystemClock.elapsedRealtime()
    override fun currentTimeMillis(): Long = System.currentTimeMillis()
}

interface PinCryptoProvider {
    fun generateSalt(): ByteArray
    fun computeHmac(salt: ByteArray, pin: String): ByteArray
}

class KeystorePinCryptoProvider : PinCryptoProvider {
    companion object {
        private const val KEY_ALIAS = "MeishiirePinKey"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    }

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        if (!keyStore.containsAlias(KEY_ALIAS)) {
            val keyGenerator = KeyGenerator.getInstance(
                KeyProperties.KEY_ALGORITHM_HMAC_SHA256,
                ANDROID_KEYSTORE
            )
            val spec = KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_SIGN
            ).build()
            keyGenerator.init(spec)
            keyGenerator.generateKey()
        }
        return keyStore.getKey(KEY_ALIAS, null) as SecretKey
    }

    override fun generateSalt(): ByteArray {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        return salt
    }

    override fun computeHmac(salt: ByteArray, pin: String): ByteArray {
        val key = getOrCreateKey()
        val mac = Mac.getInstance("HmacSHA256")
        mac.init(key)
        mac.update(salt)
        return mac.doFinal(pin.toByteArray(Charsets.UTF_8))
    }
}

interface PinStorageProvider {
    fun getBoolean(key: String, defValue: Boolean): Boolean
    fun putBoolean(key: String, value: Boolean)
    fun getString(key: String, defValue: String?): String?
    fun putString(key: String, value: String?)
    fun getInt(key: String, defValue: Int): Int
    fun putInt(key: String, value: Int)
    fun getLong(key: String, defValue: Long): Long
    fun putLong(key: String, value: Long)
    fun remove(vararg keys: String)
}

class SharedPrefsPinStorageProvider(private val context: Context) : PinStorageProvider {
    private val prefs by lazy {
        context.getSharedPreferences("meishiire_security_prefs", Context.MODE_PRIVATE)
    }
    override fun getBoolean(key: String, defValue: Boolean) = prefs.getBoolean(key, defValue)
    override fun putBoolean(key: String, value: Boolean) = prefs.edit().putBoolean(key, value).apply()
    override fun getString(key: String, defValue: String?) = prefs.getString(key, defValue)
    override fun putString(key: String, value: String?) = prefs.edit().putString(key, value).apply()
    override fun getInt(key: String, defValue: Int) = prefs.getInt(key, defValue)
    override fun putInt(key: String, value: Int) = prefs.edit().putInt(key, value).apply()
    override fun getLong(key: String, defValue: Long) = prefs.getLong(key, defValue)
    override fun putLong(key: String, value: Long) = prefs.edit().putLong(key, value).apply()
    override fun remove(vararg keys: String) {
        val edit = prefs.edit()
        keys.forEach { edit.remove(it) }
        edit.apply()
    }
}

class AppPinManager(
    private val storage: PinStorageProvider,
    private val crypto: PinCryptoProvider,
    private val clock: PinClockProvider
) {
    companion object {
        const val KEY_APP_PIN_ENABLED = "key_app_pin_enabled"
        const val KEY_PIN_SALT_HEX = "key_app_pin_salt_hex"
        const val KEY_PIN_HASH_HEX = "key_app_pin_hash_hex"
        const val KEY_PIN_FAILED_COUNT = "key_app_pin_failed_count"
        const val KEY_PIN_LOCKOUT_DURATION_MS = "key_app_pin_lockout_duration_ms"
        const val KEY_PIN_LOCKOUT_ELAPSED_DEADLINE = "key_app_pin_lockout_elapsed_deadline"
        const val KEY_PIN_LOCKOUT_WALL_DEADLINE = "key_app_pin_lockout_wall_deadline"
        const val KEY_PIN_LOCKOUT_WALL_START = "key_app_pin_lockout_wall_start"

        const val MAX_FAILED_ATTEMPTS_BEFORE_LOCKOUT = 5
        const val INITIAL_LOCKOUT_SECONDS = 30L
        const val MAX_LOCKOUT_SECONDS = 900L // 15 minutes

        @Volatile
        private var instance: AppPinManager? = null

        fun getInstance(context: Context): AppPinManager {
            return instance ?: synchronized(this) {
                instance ?: AppPinManager(
                    SharedPrefsPinStorageProvider(context.applicationContext),
                    KeystorePinCryptoProvider(),
                    SystemPinClockProvider()
                ).also { instance = it }
            }
        }
    }

    sealed class VerifyResult {
        object Success : VerifyResult()
        data class Incorrect(val remainingAttempts: Int) : VerifyResult()
        data class LockedOut(val lockoutSeconds: Long) : VerifyResult()
    }

    fun isPinEnabled(): Boolean = storage.getBoolean(KEY_APP_PIN_ENABLED, false)

    fun isValidPinFormat(pin: String): Boolean = pin.length == 4 && pin.all { it.isDigit() }

    fun setupPin(newPin: String): Boolean {
        if (!isValidPinFormat(newPin)) return false
        val salt = crypto.generateSalt()
        val hash = crypto.computeHmac(salt, newPin)
        storage.putString(KEY_PIN_SALT_HEX, bytesToHex(salt))
        storage.putString(KEY_PIN_HASH_HEX, bytesToHex(hash))
        storage.putBoolean(KEY_APP_PIN_ENABLED, true)
        resetLockoutState()
        return true
    }

    fun verifyPin(pin: String): VerifyResult {
        val remainingLockout = getRemainingLockoutSeconds()
        if (remainingLockout > 0) {
            return VerifyResult.LockedOut(remainingLockout)
        }
        if (!isValidPinFormat(pin)) {
            return recordFailure()
        }
        val saltHex = storage.getString(KEY_PIN_SALT_HEX, null) ?: return recordFailure()
        val savedHashHex = storage.getString(KEY_PIN_HASH_HEX, null) ?: return recordFailure()
        val salt = hexToBytes(saltHex)
        val computedHash = crypto.computeHmac(salt, pin)
        val computedHashHex = bytesToHex(computedHash)

        return if (constantTimeEquals(savedHashHex, computedHashHex)) {
            resetLockoutState()
            VerifyResult.Success
        } else {
            recordFailure()
        }
    }

    fun changePin(oldPin: String, newPin: String): Boolean {
        if (verifyPin(oldPin) !is VerifyResult.Success) return false
        return setupPin(newPin)
    }

    fun disablePin(currentPin: String): Boolean {
        if (verifyPin(currentPin) !is VerifyResult.Success) return false
        clearPinInternal()
        return true
    }

    fun onBiometricLockDisabled() {
        clearPinInternal()
    }

    private fun clearPinInternal() {
        storage.remove(
            KEY_APP_PIN_ENABLED,
            KEY_PIN_SALT_HEX,
            KEY_PIN_HASH_HEX,
            KEY_PIN_FAILED_COUNT,
            KEY_PIN_LOCKOUT_DURATION_MS,
            KEY_PIN_LOCKOUT_ELAPSED_DEADLINE,
            KEY_PIN_LOCKOUT_WALL_DEADLINE,
            KEY_PIN_LOCKOUT_WALL_START
        )
    }

    private fun recordFailure(): VerifyResult {
        val count = storage.getInt(KEY_PIN_FAILED_COUNT, 0) + 1
        storage.putInt(KEY_PIN_FAILED_COUNT, count)

        return if (count < MAX_FAILED_ATTEMPTS_BEFORE_LOCKOUT) {
            VerifyResult.Incorrect(MAX_FAILED_ATTEMPTS_BEFORE_LOCKOUT - count)
        } else {
            val durationSec = calculateLockoutDurationSeconds(count)
            applyLockout(durationSec)
            VerifyResult.LockedOut(durationSec)
        }
    }

    fun getRemainingLockoutSeconds(): Long {
        val durationMs = storage.getLong(KEY_PIN_LOCKOUT_DURATION_MS, 0L)
        if (durationMs <= 0L) return 0L

        val elapsedDeadline = storage.getLong(KEY_PIN_LOCKOUT_ELAPSED_DEADLINE, 0L)
        val wallStart = storage.getLong(KEY_PIN_LOCKOUT_WALL_START, 0L)
        val wallDeadline = storage.getLong(KEY_PIN_LOCKOUT_WALL_DEADLINE, 0L)

        val nowElapsed = clock.elapsedRealtimeMs()
        val nowWall = clock.currentTimeMillis()

        // Detect whether the device rebooted
        val isRebooted = (nowElapsed + durationMs) < elapsedDeadline

        if (!isRebooted) {
            val remainMs = elapsedDeadline - nowElapsed
            return if (remainMs > 0) (remainMs + 999) / 1000 else 0L
        } else {
            // Multi-check time validation after reboot
            if (nowWall < wallStart) {
                // Clock rolled back; reset full lockout duration
                applyLockout(durationMs / 1000)
                return durationMs / 1000
            }
            val remainWallMs = wallDeadline - nowWall
            return if (remainWallMs > 0) (remainWallMs + 999) / 1000 else 0L
        }
    }

    private fun calculateLockoutDurationSeconds(failedCount: Int): Long {
        val exponent = (failedCount - MAX_FAILED_ATTEMPTS_BEFORE_LOCKOUT).coerceAtLeast(0)
        var duration = INITIAL_LOCKOUT_SECONDS
        for (i in 0 until exponent) {
            duration *= 2
            if (duration >= MAX_LOCKOUT_SECONDS) return MAX_LOCKOUT_SECONDS
        }
        return duration.coerceAtMost(MAX_LOCKOUT_SECONDS)
    }

    private fun applyLockout(seconds: Long) {
        val durationMs = seconds * 1000
        val nowElapsed = clock.elapsedRealtimeMs()
        val nowWall = clock.currentTimeMillis()

        storage.putLong(KEY_PIN_LOCKOUT_DURATION_MS, durationMs)
        storage.putLong(KEY_PIN_LOCKOUT_ELAPSED_DEADLINE, nowElapsed + durationMs)
        storage.putLong(KEY_PIN_LOCKOUT_WALL_START, nowWall)
        storage.putLong(KEY_PIN_LOCKOUT_WALL_DEADLINE, nowWall + durationMs)
    }

    private fun resetLockoutState() {
        storage.remove(
            KEY_PIN_FAILED_COUNT,
            KEY_PIN_LOCKOUT_DURATION_MS,
            KEY_PIN_LOCKOUT_ELAPSED_DEADLINE,
            KEY_PIN_LOCKOUT_WALL_DEADLINE,
            KEY_PIN_LOCKOUT_WALL_START
        )
    }

    private fun bytesToHex(bytes: ByteArray): String =
        bytes.joinToString("") { "%02x".format(it) }

    private fun hexToBytes(hex: String): ByteArray {
        val result = ByteArray(hex.length / 2)
        for (i in result.indices) {
            val index = i * 2
            result[i] = hex.substring(index, index + 2).toInt(16).toByte()
        }
        return result
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.length != b.length) return false
        var result = 0
        for (i in a.indices) {
            result = result or (a[i].code xor b[i].code)
        }
        return result == 0
    }
}
