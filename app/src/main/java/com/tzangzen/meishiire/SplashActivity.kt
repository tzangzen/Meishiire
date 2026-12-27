package com.tzangzen.meishiire

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat

@SuppressLint("CustomSplashScreen")
class SplashActivity : AppCompatActivity() {

    private val splashHandler = Handler(Looper.getMainLooper())
    private var hasNavigated = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)

        val wasEnabled = BiometricLockManager.isBiometricLockEnabled(this)
        if (BiometricLockManager.shouldAuthenticate(this)) {
            BiometricLockManager.isSessionUnlocked = false
            promptBiometricAuthentication()
        } else {
            // Notify user if lock was auto-disabled after device lost screen lock credentials
            if (wasEnabled && !BiometricLockManager.isBiometricLockEnabled(this)) {
                android.widget.Toast.makeText(this, getString(R.string.biometric_lock_disabled_notice), android.widget.Toast.LENGTH_LONG).show()
            }
            // Lock disabled or within grace period: start the 1.5s splash timer
            startSplashTimer()
        }
    }

    private fun promptBiometricAuthentication() {
        if (BiometricLockManager.isAuthenticating) return
        BiometricLockManager.isAuthenticating = true

        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(this, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                BiometricLockManager.isAuthenticating = false
                if (AppPinManager.getInstance(this@SplashActivity).isPinEnabled()) {
                    val intent = android.content.Intent(this@SplashActivity, PinAuthActivity::class.java).apply {
                        putExtra(PinAuthActivity.EXTRA_MODE, PinAuthActivity.MODE_UNLOCK)
                    }
                    startActivityForResult(intent, 2001)
                } else {
                    BiometricLockManager.isSessionUnlocked = true
                    BiometricLockManager.lastBackgroundTimestamp = 0L
                    startSplashTimer()
                }
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                BiometricLockManager.isAuthenticating = false

                if (errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    errorCode == BiometricPrompt.ERROR_CANCELED
                ) {
                    finishAffinity()
                } else {
                    Toast.makeText(this@SplashActivity, errString, Toast.LENGTH_SHORT).show()
                    finishAffinity()
                }
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
            }
        })

        // Keep authenticator config identical to BiometricAuthActivity
        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.biometric_prompt_title))
            .setSubtitle(getString(R.string.biometric_prompt_subtitle))
            .setAllowedAuthenticators(BIOMETRIC_STRONG or DEVICE_CREDENTIAL)
            .build()

        prompt.authenticate(promptInfo)
    }

    private fun startSplashTimer() {
        // Show for 1500 ms (1.5 s)
        splashHandler.postDelayed({
            navigateToMain()
        }, 1500L)
    }

    private fun navigateToMain() {
        if (hasNavigated || isFinishing || isDestroyed) return
        hasNavigated = true

        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            intent.extras?.let { putExtras(it) }
        }
        startActivity(intent)
        finish()
        @Suppress("DEPRECATION")
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    override fun onDestroy() {
        splashHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 2001) {
            if (resultCode == RESULT_OK) {
                BiometricLockManager.isSessionUnlocked = true
                BiometricLockManager.lastBackgroundTimestamp = 0L
                startSplashTimer()
            } else {
                moveTaskToBack(true)
            }
        }
    }
}