package com.gomoku.client.presentation.ui

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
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
import com.gomoku.client.presentation.navigation.NavGraph
import com.gomoku.client.presentation.ui.theme.GomokuClientTheme
import com.gomoku.client.presentation.viewmodel.GameViewModel
import dagger.hilt.android.AndroidEntryPoint

private const val TAG = "MainActivity"
private const val AD_LOAD_TIMEOUT_MS = 10000L // 广告加载超时 10 秒

@AndroidEntryPoint
class MainActivity : BiometricActivity() {
    private var viewModel: GameViewModel? = null
    private var isPaused = false
    private var isAppOpenAdShown = false
    private var isMainContentReady = false
    private var shouldShowMainContent = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        enableEdgeToEdge()
        WindowCompat.setDecorFitsSystemWindows(window, false)

        enableImmersiveMode()

        // 先渲染等待界面
        setContent {
            GomokuClientTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // 等待开屏广告的加载界面
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(
                            strokeWidth = 3.dp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }

        // 异步加载开屏广告
        loadAppOpenAdWithWait()
    }

    private fun loadAppOpenAdWithWait() {
        Log.d(TAG, "开始加载开屏广告")

        // 设置超时处理
        val timeoutHandler = Handler(Looper.getMainLooper())
        val timeoutRunnable = Runnable {
            Log.w(TAG, "开屏广告加载超时，直接显示主界面")
            showMainContent()
        }
        timeoutHandler.postDelayed(timeoutRunnable, AD_LOAD_TIMEOUT_MS)

        // 开始加载广告
        if (AdManager.isInitialized()) {
            startAdLoad(timeoutHandler, timeoutRunnable)
        } else {
            // 等待 AdMob 初始化
            var waitCount = 0
            val checkHandler = Handler(Looper.getMainLooper())
            val checkRunnable = object : Runnable {
                override fun run() {
                    waitCount++
                    if (AdManager.isInitialized()) {
                        Log.d(TAG, "AdMob 已初始化，开始加载开屏广告")
                        startAdLoad(timeoutHandler, timeoutRunnable)
                    } else if (waitCount < 30) { // 最多等 3 秒
                        checkHandler.postDelayed(this, 100)
                    } else {
                        Log.w(TAG, "AdMob 初始化超时，直接显示主界面")
                        showMainContent()
                    }
                }
            }
            checkHandler.post(checkRunnable)
        }
    }

    private fun startAdLoad(timeoutHandler: Handler, timeoutRunnable: Runnable) {
        AdManager.loadRewardedAd(this)

        AdManager.loadAppOpenAd(
            context = this,
            onAdLoaded = { isLoaded ->
                Log.d(TAG, "开屏广告加载完成, isLoaded=$isLoaded")
                if (isLoaded && !isAppOpenAdShown) {
                    // 取消超时
                    timeoutHandler.removeCallbacks(timeoutRunnable)
                    isAppOpenAdShown = true
                    Log.d(TAG, "显示开屏广告")
                    AdManager.showAppOpenAd(
                        activity = this,
                        onAdDismissed = {
                            Log.d(TAG, "开屏广告已关闭，显示主界面")
                            showMainContent()
                        },
                        onAdFailed = {
                            Log.w(TAG, "开屏广告显示失败，显示主界面")
                            showMainContent()
                        }
                    )
                } else if (!isLoaded && !isAppOpenAdShown) {
                    // 加载失败，超时后会显示主界面
                    Log.w(TAG, "开屏广告加载失败，将等待超时后显示主界面")
                }
            }
        )
    }

    private fun showMainContent() {
        if (isMainContentReady) return
        isMainContentReady = true

        Log.d(TAG, "显示主界面内容")

        setContent {
            val vm: GameViewModel = hiltViewModel()
            viewModel = vm
            val currentTheme by vm.appTheme.collectAsState()

            GomokuClientTheme(theme = currentTheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    val navController = rememberNavController()

                    NavGraph(
                        navController = navController,
                        viewModel = vm
                    )
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        enableImmersiveMode()
        isPaused = false
        viewModel?.onAppResumed()
    }

    override fun onPause() {
        super.onPause()
        isPaused = true
        viewModel?.onAppPaused()
    }

    override fun onStop() {
        super.onStop()
        if (isPaused) {
            viewModel?.onAppSavingState()
        }
    }

    private fun enableImmersiveMode() {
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
