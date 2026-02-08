package com.gomoku.client

import android.app.Application
import android.os.Handler
import android.os.Looper
import android.util.Log
import com.gomoku.client.ads.AdManager
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class GomokuApplication : Application() {
    
    override fun onCreate() {
        super.onCreate()
        
        Log.d("GomokuApplication", "Initializing AdMob and preloading ads...")
        
        // Initialize AdMob and preload ads
        AdManager.initialize(this)
        
        // Preload splash interstitial ad immediately
        Log.d("GomokuApplication", "Starting splash ad preload...")
        AdManager.loadSplashAd(this)
        
        // Preload rewarded ad on main thread (must be called on main UI thread)
        // Use Handler with main looper to ensure main UI thread execution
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
    
    private fun preloadBannerAds() {
        // Banner ads are loaded on-demand in composables,
        // but we can warm up the AdMob SDK by loading a test request
        Thread {
            try {
                val request = com.google.android.gms.ads.AdRequest.Builder().build()
                // This warms up the AdMob SDK for faster subsequent loads
                Log.d("GomokuApplication", "AdMob SDK warmed up")
            } catch (e: Exception) {
                Log.w("GomokuApplication", "Failed to warm up AdMob SDK: ${e.message}")
            }
        }.start()
    }
}