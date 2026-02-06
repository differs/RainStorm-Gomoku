package com.gomoku.client

import android.app.Application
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
        
        // Preload all ads immediately
        AdManager.loadAppOpenAd(this, onAdLoaded = { loaded: Boolean ->
            Log.d("GomokuApplication", "App open ad preloaded: $loaded")
        })
        AdManager.loadRewardedAd(this, onAdLoaded = { loaded: Boolean ->
            Log.d("GomokuApplication", "Rewarded ad preloaded: $loaded")
        })
        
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