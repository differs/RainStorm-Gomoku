package com.gomoku.client.presentation.ui

import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import com.gomoku.client.crypto.KeyUnlockManager

open class BiometricActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "BiometricActivity"
    }

    fun authenticateWithBiometrics(callback: (KeyUnlockManager.AuthResult) -> Unit) {
        Log.d(TAG, "authenticateWithBiometrics() called")

        val biometricManager = BiometricManager.from(this)
        val canAuthenticate = biometricManager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
            BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )

        Log.d(TAG, "Biometric availability: $canAuthenticate")

        if (canAuthenticate != BiometricManager.BIOMETRIC_SUCCESS) {
            Log.e(TAG, "Biometric not available: $canAuthenticate")
            callback(KeyUnlockManager.AuthResult.Error(-1, "Biometric not available: $canAuthenticate"))
            return
        }

        val executor = ContextCompat.getMainExecutor(this)

        val authCallback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                Log.d(TAG, "onAuthenticationSucceeded")
                callback(KeyUnlockManager.AuthResult.Success)
            }

            override fun onAuthenticationFailed() {
                Log.d(TAG, "onAuthenticationFailed")
                callback(KeyUnlockManager.AuthResult.Failed)
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                Log.d(TAG, "onAuthenticationError: $errorCode, $errString")
                if (errorCode == BiometricPrompt.ERROR_USER_CANCELED ||
                    errorCode == BiometricPrompt.ERROR_NEGATIVE_BUTTON) {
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

        Log.d(TAG, "Calling biometricPrompt.authenticate()")
        try {
            biometricPrompt.authenticate(promptInfo)
        } catch (e: Exception) {
            Log.e(TAG, "Error showing biometric prompt: ${e.message}")
            callback(KeyUnlockManager.AuthResult.Error(-1, e.message ?: "Unknown error"))
        }
    }
}
