package com.gomoku.client

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.gomoku.client.ads.AdManager
import com.gomoku.client.ads.HideAdsManager
import dagger.hilt.android.HiltAndroidApp
import timber.log.Timber

@HiltAndroidApp
class GomokuApplication : Application() {

    override fun onCreate() {
        super.onCreate()

        // Initialize Timber
        Timber.plant(Timber.DebugTree())

        // Initialize HideAdsManager
        HideAdsManager.init(this)

        Log.d("GomokuApplication", "Initializing AdMob...")

        // Initialize AdMob and preload ads after initialization completes
        AdManager.initialize(this) {
            // This callback runs after MobileAds is fully initialized
            Log.d("GomokuApplication", "MobileAds initialized, preloading ads...")

            // Preload rewarded ad on main thread
            Handler(Looper.getMainLooper()).post {
                try {
                    Log.d("GomokuApplication", "Starting rewarded ad preload...")
                    AdManager.loadRewardedAd(this)
                    Log.d("GomokuApplication", "Rewarded ad preload completed")
                } catch (e: Exception) {
                    Log.e("GomokuApplication", "Error preloading rewarded ad: ${e.message}", e)
                }
            }

            // Preload banner ads in the background
            preloadBannerAds()
        }
    }

    private fun preloadBannerAds() {
        Thread {
            try {
                val request = com.google.android.gms.ads.AdRequest.Builder().build()
                Log.d("GomokuApplication", "AdMob SDK warmed up")
            } catch (e: Exception) {
                Log.w("GomokuApplication", "Failed to warm up AdMob SDK: ${e.message}")
            }
        }.start()
    }
}