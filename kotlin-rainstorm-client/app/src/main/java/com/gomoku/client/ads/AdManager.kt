package com.gomoku.client.ads

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.MobileAds
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.appopen.AppOpenAd.AppOpenAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

object AdManager {
    private const val TAG = "AdManager"
    
    // Splash/Opening screen app open ad (开屏广告)
    const val APP_OPEN_AD_UNIT_ID = "ca-app-pub-3940256099942544/9257395921"
    // Interstitial ad (插页式广告)
    const val INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-3940256099942544/1033173712"
    // Banner ads (横幅广告)
    const val BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/6300978111"
    const val ADAPTIVE_BANNER_AD_UNIT_ID = "ca-app-pub-3940256099942544/9214589741"
    // Rewarded ads (奖励广告)
    const val REWARDED_AD_UNIT_ID = "ca-app-pub-3940256099942544/5224354917"
    const val REWARDED_INTERSTITIAL_AD_UNIT_ID = "ca-app-pub-3940256099942544/5354046379"
    // Native ads (原生广告)
    const val NATIVE_AD_UNIT_ID = "ca-app-pub-3940256099942544/2247696110"
    const val NATIVE_VIDEO_AD_UNIT_ID = "ca-app-pub-3940256099942544/1044960115"
    
    private const val MAX_RETRY_COUNT = 3
    private const val INITIAL_RETRY_DELAY_MS = 1000L
    
    private var rewardedAd: RewardedAd? = null
    private var isLoadingRewardedAd = false
    private var rewardedAdRetryCount = 0
    
    // App open ad for splash screen
    private var appOpenAd: AppOpenAd? = null
    private var isLoadingAppOpenAd = false
    private var appOpenAdLoadTime: Long = 0
    private var appOpenAdRetryCount = 0
    
    private var preloadJob: Job? = null
    private const val preloadIntervalMs = 30000L
    
    private var isMobileAdsInitialized = false

    fun initialize(context: Context, onInitialized: (() -> Unit)? = null) {
        MobileAds.initialize(context) { status ->
            Log.d(TAG, "MobileAds initialized: $status")
            isMobileAdsInitialized = true
            startPeriodicPreload(context)
            onInitialized?.invoke()
        }
    }

    fun isInitialized(): Boolean = isMobileAdsInitialized
    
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
        loadAppOpenAd(context, null, withRetry = false)
    }
    
    fun stopPeriodicPreload() {
        preloadJob?.cancel()
        preloadJob = null
    }
    
    fun loadAppOpenAd(context: Context, onAdLoaded: ((Boolean) -> Unit)? = null, withRetry: Boolean = true) {
        Log.d(TAG, "loadAppOpenAd called, withRetry=$withRetry, existingAd=${appOpenAd != null}")
        if (isLoadingAppOpenAd) {
            onAdLoaded?.invoke(appOpenAd != null)
            return
        }
        
        if (appOpenAd != null && isAppOpenAdNotOld()) {
            onAdLoaded?.invoke(true)
            return
        }
        
        isLoadingAppOpenAd = true
        val request = AdRequest.Builder().build()
        
        AppOpenAd.load(
            context,
            APP_OPEN_AD_UNIT_ID,
            request,
            object : AppOpenAdLoadCallback() {
                override fun onAdLoaded(ad: AppOpenAd) {
                    Log.d(TAG, "App open ad loaded")
                    appOpenAd = ad
                    isLoadingAppOpenAd = false
                    appOpenAdLoadTime = System.currentTimeMillis()
                    appOpenAdRetryCount = 0
                    onAdLoaded?.invoke(true)
                }
                
                override fun onAdFailedToLoad(loadAdError: LoadAdError) {
                    Log.w(TAG, "App open ad failed to load: ${loadAdError.message}, code=${loadAdError.code}, domain=${loadAdError.domain}")
                    isLoadingAppOpenAd = false
                    appOpenAd = null
                    
                    if (withRetry && appOpenAdRetryCount < 1) {
                        appOpenAdRetryCount++
                        Log.d(TAG, "Retrying app open ad load")
                        CoroutineScope(Dispatchers.Main).launch {
                            delay(INITIAL_RETRY_DELAY_MS * 2)
                            loadAppOpenAd(context, onAdLoaded, withRetry)
                        }
                    } else {
                        appOpenAdRetryCount = 0
                        onAdLoaded?.invoke(false)
                    }
                }
            }
        )
    }
    
    private fun isAppOpenAdNotOld(): Boolean {
        val fourHoursInMillis: Long = 4 * 60 * 60 * 1000
        return System.currentTimeMillis() - appOpenAdLoadTime < fourHoursInMillis
    }
    
    fun isAppOpenAdReady(): Boolean = appOpenAd != null && isAppOpenAdNotOld()
    
    fun showAppOpenAd(activity: Activity, onAdDismissed: () -> Unit, onAdFailed: (() -> Unit)? = null) {
        if (!isAppOpenAdReady()) {
            Log.d(TAG, "App open ad not ready")
            onAdFailed?.invoke()
            onAdDismissed()
            return
        }
        
        appOpenAd?.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdDismissedFullScreenContent() {
                Log.d(TAG, "App open ad dismissed")
                appOpenAd = null
                loadAppOpenAd(activity)
                onAdDismissed()
            }
            
            override fun onAdFailedToShowFullScreenContent(adError: com.google.android.gms.ads.AdError) {
                Log.w(TAG, "App open ad failed to show: ${adError.message}")
                appOpenAd = null
                onAdFailed?.invoke()
                onAdDismissed()
            }
        }
        
        appOpenAd?.show(activity)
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
    val isAdHidden = LocalAdsHidden.current
    
    if (isAdHidden) {
        Spacer(modifier = modifier.height(50.dp))
        return
    }
    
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
    val isAdHidden = LocalAdsHidden.current
    
    if (isAdHidden) {
        Spacer(modifier = modifier.height(50.dp))
        return
    }
    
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
