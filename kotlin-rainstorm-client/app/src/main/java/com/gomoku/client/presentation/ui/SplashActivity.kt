package com.gomoku.client.presentation.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import com.gomoku.client.ads.AdManager
import com.gomoku.client.data.preferences.ConsentPreferencesManager
import com.gomoku.client.data.repository.GameNetworkRepository
import com.gomoku.client.util.ConsentConfigLoader
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.random.Random

private const val TAG = "SplashActivity"

@SuppressLint("CustomSplashScreen")
@AndroidEntryPoint
class SplashActivity : ComponentActivity() {

    @Inject
    lateinit var networkRepository: GameNetworkRepository

    private val splashImages = listOf(
        com.gomoku.client.R.drawable.splash_warm_cream_pos0,
        com.gomoku.client.R.drawable.splash_warm_cream_pos_30,
        com.gomoku.client.R.drawable.splash_warm_cream_pos_60,
        com.gomoku.client.R.drawable.splash_warm_cream_pos_80,
        com.gomoku.client.R.drawable.splash_warm_cream_pos_100,
        com.gomoku.client.R.drawable.splash_soft_gray_pos0,
        com.gomoku.client.R.drawable.splash_soft_gray_pos_30,
        com.gomoku.client.R.drawable.splash_soft_gray_pos_60,
        com.gomoku.client.R.drawable.splash_soft_gray_pos_80,
        com.gomoku.client.R.drawable.splash_soft_gray_pos_100
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "SplashActivity onCreate")

        // Check if user consent is required
        val needsConsent = checkConsentRequired()

        if (needsConsent) {
            // Navigate to consent screen first
            Log.d(TAG, "Consent required, navigating to consent screen")
            navigateToConsent()
        } else {
            // User has consented, allow network connections
            com.gomoku.client.data.repository.hasUserConsent = true
            Log.d(TAG, "User consent confirmed, enabling network connections")
            
            // Try to show app open ad, otherwise proceed to main
            Log.d(TAG, "Consent already given, checking for ads")
            if (AdManager.isAppOpenAdReady()) {
                Log.d(TAG, "Showing app open ad")
                AdManager.showAppOpenAd(
                    activity = this@SplashActivity,
                    onAdDismissed = {
                        Log.d(TAG, "App open ad dismissed, navigating to main")
                        navigateToMain()
                    },
                    onAdFailed = {
                        Log.d(TAG, "App open ad failed to show, navigating to main")
                        navigateToMain()
                    }
                )
            } else {
                Log.d(TAG, "App open ad not ready, navigating to main")
                navigateToMain()
            }
        }
    }

    /**
     * Check if user needs to give consent
     * Returns true if:
     * 1. No consent record exists
     * 2. Consent version is outdated
     */
    private fun checkConsentRequired(): Boolean {
        return try {
            val consentManager = ConsentPreferencesManager(this)
            
            // If no consent record exists, need consent
            if (!consentManager.hasConsented()) {
                Log.d(TAG, "No consent record found, consent required")
                return true
            }
            
            // Check if version needs update
            val currentVersions = ConsentConfigLoader.loadVersionsSync(this)
            if (consentManager.needsReconsent(currentVersions)) {
                Log.d(TAG, "Consent version outdated, re-consent required")
                return true
            }
            
            Log.d(TAG, "Consent already given and up to date")
            false
        } catch (e: Exception) {
            Log.e(TAG, "Error checking consent: ${e.message}")
            // Default to requiring consent on error
            true
        }
    }

    private fun navigateToConsent() {
        Log.d(TAG, "Navigating to consent screen")
        try {
            val intent = Intent(this, ConsentActivity::class.java)
            startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start ConsentActivity: ${e.message}")
            // Fallback to main if consent activity not found
            navigateToMain()
        }
        finish()
    }

    private fun navigateToMain() {
        Log.d(TAG, "Navigating to main")
        try {
            val intent = Intent(this, MainActivity::class.java)
            startActivity(intent)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start MainActivity: ${e.message}")
        }
        finish()
    }
}
