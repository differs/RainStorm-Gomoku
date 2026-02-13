package com.gomoku.client.presentation.ui

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.WindowInsets
import android.view.WindowInsetsController
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.compose.rememberNavController
import com.gomoku.client.ads.AdManager
import com.gomoku.client.ads.HideAdsManager
import com.gomoku.client.ads.LocalAdsHidden
import com.gomoku.client.crypto.KeyUnlockManager
import com.gomoku.client.data.repository.GameNetworkRepository
import com.gomoku.client.presentation.navigation.NavGraph
import com.gomoku.client.presentation.ui.theme.AppTheme
import com.gomoku.client.presentation.ui.theme.GomokuClientTheme
import com.gomoku.client.presentation.viewmodel.SettingsViewModel
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

private const val TAG = "MainActivity"
private const val AD_LOAD_TIMEOUT_MS = 10000L

@AndroidEntryPoint
class MainActivity : BiometricActivity() {
    private var isPaused = false
    private var isMainContentReady = false

    @Inject
    lateinit var networkRepository: GameNetworkRepository

    @Inject
    lateinit var keyUnlockManager: KeyUnlockManager

    override fun onCreate(savedInstanceState: Bundle?) {
        Timber.tag(TAG).i("onCreate")
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        enableImmersiveMode()

        // 检查用户是否已同意隐私政策，允许网络连接
        val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
        val hasConsent = prefs.getBoolean("user_consent_given", false)
        if (hasConsent) {
            com.gomoku.client.data.repository.hasUserConsent = true
            Timber.tag(TAG).d("User consent confirmed in MainActivity, enabling network")
        }

        // 监听连接事件，需要认证时弹出认证对话框
        CoroutineScope(Dispatchers.Main).launch {
            networkRepository.connectionEvents.collect { event ->
                when (event) {
                    is GameNetworkRepository.ConnectionEvent.AuthRequired -> {
                        Timber.tag(TAG).w("Auth required for connection, showing biometric dialog...")
                        showBiometricAuthDialog()
                    }
                    else -> { /* 其他事件不需要处理 */ }
                }
            }
        }

        setContent {
            val settingsViewModel: SettingsViewModel = hiltViewModel()
            val appTheme by settingsViewModel.appTheme.collectAsState(initial = AppTheme.CLASSIC)

            GomokuClientTheme(theme = appTheme) {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalAdsHidden provides HideAdsManager.isAdsHidden
                ) {
                    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(strokeWidth = 3.dp)
                        }
                    }
                }
            }
        }

        loadAppOpenAdWithWait()
    }

    private fun showBiometricAuthDialog() {
        Timber.tag(TAG).d("Showing biometric authentication dialog")
        authenticateWithBiometrics { result ->
            when (result) {
                is KeyUnlockManager.AuthResult.Success -> {
                    Timber.tag(TAG).d("Biometric auth success from MainActivity")
                    // 认证成功后会自动通过 keyUnlockManager.isUnlocked 状态传播
                }
                is KeyUnlockManager.AuthResult.Failed -> {
                    Timber.tag(TAG).e("Biometric auth failed from MainActivity")
                }
                is KeyUnlockManager.AuthResult.Error -> {
                    Timber.tag(TAG).e("Biometric auth error from MainActivity: ${result.message}")
                }
                is KeyUnlockManager.AuthResult.Cancelled -> {
                    Timber.tag(TAG).d("Biometric auth cancelled from MainActivity")
                }
            }
        }
    }

    private fun loadAppOpenAdWithWait() {
        val timeoutHandler = Handler(Looper.getMainLooper())
        val timeoutRunnable = Runnable {
            Timber.tag(TAG).w("Ad load timeout, entering main content")
            showMainContent()
        }
        timeoutHandler.postDelayed(timeoutRunnable, AD_LOAD_TIMEOUT_MS)

        if (AdManager.isInitialized()) {
            startAdLoad(timeoutHandler, timeoutRunnable)
        } else {
            var waitCount = 0
            val checkHandler = Handler(Looper.getMainLooper())
            val checkRunnable = object : Runnable {
                override fun run() {
                    waitCount++
                    Timber.tag(TAG).d("Waiting for AdManager init: $waitCount")
                    if (AdManager.isInitialized()) {
                        startAdLoad(timeoutHandler, timeoutRunnable)
                    } else if (waitCount < 10) {
                        checkHandler.postDelayed(this, 500)
                    } else {
                        Timber.tag(TAG).w("AdManager init timeout")
                        showMainContent()
                    }
                }
            }
            checkHandler.post(checkRunnable)
        }
    }

    private fun startAdLoad(timeoutHandler: Handler, timeoutRunnable: Runnable) {
        Timber.tag(TAG).d("startAdLoad")
        AdManager.loadAppOpenAd(
            context = this,
            onAdLoaded = { success ->
                Timber.tag(TAG).d("App open ad loaded: $success")
                isMainContentReady = true
                timeoutHandler.removeCallbacks(timeoutRunnable)
                if (success) {
                    Timber.tag(TAG).d("Showing app open ad...")
                    AdManager.showAppOpenAd(
                        activity = this,
                        onAdDismissed = {
                            Timber.tag(TAG).d("App open ad dismissed")
                            showMainContent()
                        },
                        onAdFailed = {
                            Timber.tag(TAG).e("App open ad failed to show")
                            showMainContent()
                        }
                    )
                } else {
                    showMainContent()
                }
            }
        )
    }

    private fun showMainContent() {
        Timber.tag(TAG).d("showMainContent")
        isMainContentReady = true
        setContent {
            val settingsViewModel: SettingsViewModel = hiltViewModel()
            val appTheme by settingsViewModel.appTheme.collectAsState(initial = AppTheme.CLASSIC)

            GomokuClientTheme(theme = appTheme) {
                androidx.compose.runtime.CompositionLocalProvider(
                    LocalAdsHidden provides HideAdsManager.isAdsHidden
                ) {
                    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                        val navController = rememberNavController()
                        Timber.tag(TAG).d("Setting up navigation...")
                        NavGraph(navController = navController)
                    }
                }
            }
        }
    }

    override fun onResume() {
        Timber.tag(TAG).d("onResume - isPaused=$isPaused, isMainContentReady=$isMainContentReady")
        super.onResume()
        isPaused = false

        // When resuming from background, we need to handle the KeyUnlockManager state
        // The singleton survives activity recreation but its internal state might be stale
        if (::keyUnlockManager.isInitialized) {
            val currentState = keyUnlockManager.unlockState.value
            Timber.tag(TAG).d("onResume - KeyUnlockManager state: $currentState")

            // If we were unlocked but the state was reset, we need to re-validate
            // For safety, lock the manager on resume so user re-authenticates
            // This prevents the ClassCastException from stale EntryPoint references
            if (currentState is KeyUnlockManager.UnlockState.Unlocked) {
                Timber.tag(TAG).w("onResume - Unlocked state detected on resume, re-checking...")
                // Don't auto-re-authenticate, instead lock and let the UI handle auth when needed
                // This prevents crashes from stale Hilt EntryPoint references
                keyUnlockManager.lock()
            }
        }
    }

    override fun onPause() {
        Timber.tag(TAG).d("onPause")
        super.onPause()
        isPaused = true
    }

    private fun enableImmersiveMode() {
        Timber.tag(TAG).d("enableImmersiveMode")
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
            window.insetsController?.let { controller ->
                controller.hide(WindowInsets.Type.statusBars() or WindowInsets.Type.navigationBars())
                controller.systemBarsBehavior = WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            }
        } else {
            @Suppress("DEPRECATION")
            window.decorView.systemUiVisibility = (
                android.view.View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                or android.view.View.SYSTEM_UI_FLAG_FULLSCREEN
                or android.view.View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or android.view.View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
            )
        }
    }
}