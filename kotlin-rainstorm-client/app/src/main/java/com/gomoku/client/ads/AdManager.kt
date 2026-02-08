package com.gomoku.client.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object AdManager {
    private const val TAG = "AdManager"
    
    // Splash/Opening screen interstitial ad
    const val SPLASH_AD_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"
    const val BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/6300978111"
    const val ADAPTIVE_BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/9214589741"
    const val REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"
    
    private const val MAX_RETRY_COUNT = 3
    private const val INITIAL_RETRY_DELAY_MS = 1000L
    
    private var rewardedAd: RewardedAd? = null
    private var isLoadingRewardedAd = false
    private var rewardedAdRetryCount = 0
    
    // Changed from AppOpenAd to InterstitialAd for splash screen
    private var splashInterstitialAd: InterstitialAd? = null
    private var isLoadingSplashAd = false
    private var splashAdLoadTime: Long = 0
    private var splashAdRetryCount = 0
    
    private var preloadJob: Job? = null
    private const val preloadIntervalMs = 30000L
    
    fun initialize(context: Context) {
        MobileAds.initialize(context) { status ->
            Log.d(TAG, "MobileAds initialized: $status")
        }
        startPeriodicPreload(context)
    }
    
    private fun startPeriodicPreload(context: Context) {
        preloadJob?.cancel()
        preloadJob = CoroutineScope(Dispatchers.Main).launch {
            while (true) {
                preloadAllAds(context)
                delay(preloadIntervalMs)
            }
        }
    }
    
    fun preloadAllAds(context: Context) {
        loadRewardedAd(context, null, withRetry = false)
        loadSplashAd(context, null, withRetry = false)
    }
    
    fun stopPeriodicPreload() {
        preloadJob?.cancel()
        preloadJob = null
    }
    
    fun loadSplashAd(context: Context, onAdLoaded: ((Boolean) -> Unit)? = null, withRetry: Boolean = true) {
        if (isLoadingSplashAd) {
            onAdLoaded?.invoke(splashInterstitialAd != null)
            return
        }
        
        if (splashInterstitialAd != null && isSplashAdNotOld()) {
            onAdLoaded?.invoke(true)
            return
        }
        
        isLoadingSplashAd = true
        val request = AdRequest.Builder().build()
        
        InterstitialAd.load(
            context,
            SPLASH_AD_UNIT_ID,
            request,
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    Log.d(TAG, "Splash interstitial ad loaded")
                    splashInterstitialAd = ad
                    isLoadingSplashAd = false
                    splashAdLoadTime = System.currentTimeMillis()
                    splashAdRetryCount = 0
                    onAdLoaded?.invoke(true)
                }
                
                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    Log.w(TAG, "Splash ad failed to load: ${loadAdError.message}")
                    isLoadingSplashAd = false
                    splashInterstitialAd = null
                    
                    if (withRetry && splashAdRetryCount < 1) {
                        splashAdRetryCount++
                        Log.d(TAG, "Retrying splash ad load")
                        CoroutineScope(Dispatchers.Main).launch {
                            delay(INITIAL_RETRY_DELAY_MS * 2)
                            loadSplashAd(context, onAdLoaded, withRetry)
                        }
                    } else {
                        splashAdRetryCount = 0
                        onAdLoaded?.invoke(false)
                    }
                }
            }
        )
    }
    
    private fun isSplashAdNotOld(): Boolean {
        val fourHoursInMillis: Long = 4 * 60 * 60 * 1000
        return System.currentTimeMillis() - splashAdLoadTime < fourHoursInMillis
    }
    
    fun isSplashAdReady(): Boolean = splashInterstitialAd != null && isSplashAdNotOld()
    
    fun showSplashAd(activity: Activity, onAdDismissed: () -> Unit, onAdFailed: (() -> Unit)? = null) {
        if (!isSplashAdReady()) {
            Log.d(TAG, "Splash ad not ready")
            onAdFailed?.invoke()
            onAdDismissed()
            return
        }
        
        splashInterstitialAd?.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                Log.d(TAG, "Splash ad dismissed")
                splashInterstitialAd = null
                loadSplashAd(activity)
                onAdDismissed()
            }
            
            override fun onAdFailedToShowFullScreenContent(adError: com.google.android.gms.ads.AdError) {
                Log.w(TAG, "Splash ad failed to show: ${adError.message}")
                splashInterstitialAd = null
                onAdFailed?.invoke()
                onAdDismissed()
            }
        }
        
        splashInterstitialAd?.show(activity)
    }
    
    fun loadRewardedAd(context: Context, onAdLoaded: ((Boolean) -> Unit)? = null, withRetry: Boolean = true) {
        if (isLoadingRewardedAd) {
            onAdLoaded?.invoke(rewardedAd != null)
            return
        }
        
        if (rewardedAd != null) {
            onAdLoaded?.invoke(true)
            return
        }
        
        isLoadingRewardedAd = true
        val request = AdRequest.Builder().build()
        
        RewardedAd.load(
            context,
            REWARDED_AD_UNIT_ID,
            request,
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    Log.d(TAG, "Rewarded ad loaded")
                    rewardedAd = ad
                    isLoadingRewardedAd = false
                    rewardedAdRetryCount = 0
                    onAdLoaded?.invoke(true)
                }
                
                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    Log.w(TAG, "Rewarded ad failed: ${loadAdError.message}")
                    isLoadingRewardedAd = false
                    rewardedAd = null
                    
                    if (withRetry && rewardedAdRetryCount < MAX_RETRY_COUNT) {
                        rewardedAdRetryCount++
                        val delayMs = INITIAL_RETRY_DELAY_MS * (1 shl (rewardedAdRetryCount - 1))
                        Log.d(TAG, "Retrying rewarded ad in ${delayMs}ms")
                        CoroutineScope(Dispatchers.Main).launch {
                            delay(delayMs)
                            loadRewardedAd(context, onAdLoaded, withRetry)
                        }
                    } else {
                        rewardedAdRetryCount = 0
                        onAdLoaded?.invoke(false)
                    }
                }
            }
        )
    }
    
    fun showRewardedAd(activity: Activity, onAdDismissed: (Boolean) -> Unit, onAdFailed: (() -> Unit)? = null) {
        if (rewardedAd == null) {
            Log.w(TAG, "Rewarded ad not available")
            onAdFailed?.invoke()
            onAdDismissed(false)
            return
        }

        var earnedReward = false

        rewardedAd?.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                Log.d(TAG, "Rewarded ad dismissed, earnedReward=$earnedReward")
                rewardedAd = null
                loadRewardedAd(activity)
                // Only call onAdDismissed if we haven't already called it from the reward callback
                if (earnedReward) {
                    onAdDismissed(true)
                } else {
                    onAdDismissed(false)
                }
            }

            override fun onAdFailedToShowFullScreenContent(adError: com.google.android.gms.ads.AdError) {
                Log.w(TAG, "Rewarded ad failed to show: ${adError.message}")
                rewardedAd = null
                onAdFailed?.invoke()
                onAdDismissed(false)
            }
        }

        rewardedAd?.show(activity) { rewardItem ->
            Log.d(TAG, "Rewarded ad earned: ${rewardItem.amount}")
            earnedReward = true
            onAdDismissed(true)
        }
    }
    
    fun isRewardedAdLoaded(): Boolean = rewardedAd != null
}

@Composable
fun BannerAdView(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val adView = remember {
        AdView(context).apply {
            adUnitId = AdManager.BANNER_AD_UNIT_ID
            setAdSize(AdSize.BANNER)
        }
    }

    DisposableEffect(adView) {
        adView.loadAd(AdRequest.Builder().build())
        onDispose { adView.destroy() }
    }

    AndroidView(factory = { adView }, modifier = modifier)
}

@Composable
fun AdaptiveBannerAdView(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val activity = context as? android.app.Activity
    val adSize = remember(activity) {
        activity?.let {
            AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(it, it.window.attributes.width)
        } ?: AdSize.BANNER
    }
    val adView = remember(adSize) { AdView(context).apply { adUnitId = AdManager.ADAPTIVE_BANNER_AD_UNIT_ID } }
    
    DisposableEffect(adView) {
        adView.setAdSize(adSize)
        adView.loadAd(AdRequest.Builder().build())
        onDispose { adView.destroy() }
    }
    
    AndroidView(factory = { adView }, modifier = modifier)
}
