package com.gomoku.client.presentation.ui

import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import com.gomoku.client.crypto.KeyUnlockManager
import timber.log.Timber

open class BiometricActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "BiometricActivity"
    }

    fun authenticateWithBiometrics(callback: (KeyUnlockManager.AuthResult) -> Unit) {
        Timber.tag(TAG).d("🔐🔑 authenticateWithBiometrics() called")

        val biometricManager = BiometricManager.from(this)
        val canAuthenticate = biometricManager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )

        Timber.tag(TAG).d("🔐🔑 Biometric availability: $canAuthenticate")

        if (canAuthenticate != BiometricManager.BIOMETRIC_SUCCESS) {
            Timber.tag(TAG).e("🔐❌ Biometric not available: $canAuthenticate")
            callback(KeyUnlockManager.AuthResult.Error(-1, "Biometric not available: $canAuthenticate"))
            return
        }

        val executor = ContextCompat.getMainExecutor(this)

        val authCallback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                Timber.tag(TAG).d("🔐✅ onAuthenticationSucceeded")
                callback(KeyUnlockManager.AuthResult.Success)
            }

            override fun onAuthenticationFailed() {
                Timber.tag(TAG).w("🔐❗ onAuthenticationFailed")
                callback(KeyUnlockManager.AuthResult.Failed)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                Timber.tag(TAG).e("🔐❌ onAuthenticationError: errorCode=$errorCode, errString=$errString")
                if (errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
                    Timber.tag(TAG).w("🔐❌ User cancelled biometric auth")
                    callback(KeyUnlockManager.AuthResult.Cancelled)
                } else {
                    callback(KeyUnlockManager.AuthResult.Error(errorCode, errString.toString()))
                }
            }
        }

        val biometricPrompt = BiometricPrompt(this, executor, authCallback)

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Identity Verification")
            .setSubtitle("Authenticate to generate or access cryptographic keys")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()

        Timber.tag(TAG).d("🔐🔑 Calling biometricPrompt.authenticate()")
        try {
            biometricPrompt.authenticate(promptInfo)
        } catch (e: Exception) {
            Timber.tag(TAG).e("🔐❌ Exception showing biometric prompt: ${e.message}")
            callback(KeyUnlockManager.AuthResult.Error(-1, e.message ?: "Unknown error"))
        }
    }
}
