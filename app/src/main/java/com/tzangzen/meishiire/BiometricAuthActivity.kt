package com.tzangzen.meishiire

import androidx.activity.addCallback
import com.tzangzen.meishiire.util.EdgeToEdgeHelper

import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat

class BiometricAuthActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_biometric_auth)

        val rootLayout = findViewById<android.view.View>(R.id.rootLayoutBiometric) ?: findViewById(android.R.id.content)
        EdgeToEdgeHelper.applyEdgeToEdge(this, rootLayout, applyTopPadding = true, applyBottomPadding = true)

        onBackPressedDispatcher.addCallback(this) {
            moveTaskToBack(true)
        }

        if (!BiometricLockManager.isDeviceProtected(this)) {
            BiometricLockManager.setBiometricLockEnabled(this, false)
            BiometricLockManager.isSessionUnlocked = true
            Toast.makeText(this, getString(R.string.biometric_lock_disabled_notice), Toast.LENGTH_LONG).show()
            finish()
            return
        }

        if (!BiometricLockManager.isBiometricLockEnabled(this)) {
            BiometricLockManager.isSessionUnlocked = true
            finish()
            return
        }
    }

    private fun promptBiometric() {
        if (BiometricLockManager.isAuthenticating) return
        BiometricLockManager.isAuthenticating = true

        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(this, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)
                BiometricLockManager.isAuthenticating = false
                if (AppPinManager.getInstance(this@BiometricAuthActivity).isPinEnabled()) {
                    val intent = android.content.Intent(this@BiometricAuthActivity, PinAuthActivity::class.java).apply {
                        putExtra(PinAuthActivity.EXTRA_MODE, PinAuthActivity.MODE_UNLOCK)
                    }
                    startActivityForResult(intent, 2003)
                } else {
                    BiometricLockManager.isSessionUnlocked = true
                    BiometricLockManager.lastBackgroundTimestamp = 0L
                    finish()
                }
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                BiometricLockManager.isAuthenticating = false
                if (errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON ||
                    errorCode == BiometricPrompt.ERROR_CANCELED
                ) {
                    moveTaskToBack(true)
                    finish()
                } else {
                    Toast.makeText(this@BiometricAuthActivity, errString, Toast.LENGTH_SHORT).show()
                    moveTaskToBack(true)
                    finish()
                }
            }

            override fun onAuthenticationFailed() {
                super.onAuthenticationFailed()
            }
        })

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.biometric_prompt_title))
            .setSubtitle(getString(R.string.biometric_prompt_subtitle))
            .setAllowedAuthenticators(
                androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG or
                androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()

        prompt.authenticate(promptInfo)
    }

    override fun onResume() {
        super.onResume()
        if (BiometricLockManager.isSessionUnlocked) {
            finish()
        } else if (!BiometricLockManager.isAuthenticating) {
            promptBiometric()
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 2003) {
            if (resultCode == RESULT_OK) {
                BiometricLockManager.isSessionUnlocked = true
                BiometricLockManager.lastBackgroundTimestamp = 0L
                finish()
            } else {
                moveTaskToBack(true)
            }
        }
    }
}