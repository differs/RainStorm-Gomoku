package com.gomoku.client.presentation.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.OnBackPressedCallback
import com.gomoku.client.data.preferences.ConsentPreferencesManager
import com.gomoku.client.presentation.ui.screens.home.PrivacyConsentScreen
import com.gomoku.client.presentation.ui.theme.GomokuClientTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class ConsentActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // 拦截返回键，防止用户跳过同意流程
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                // Do nothing - 用户必须明确同意或拒绝
            }
        })
        
        enableEdgeToEdge()
        
        setContent {
            GomokuClientTheme {
                PrivacyConsentScreen(
                    onConsentGranted = {
                        // User agreed - set consent flag and navigate to main
                        setConsentGiven()
                        navigateToMain()
                    },
                    onConsentDenied = {
                        // User declined - show message and exit
                        finish()
                    }
                )
            }
        }
    }

    private fun setConsentGiven() {
        try {
            // 通过 SharedPreferences 设置全局标记
            val prefs = getSharedPreferences("app_prefs", MODE_PRIVATE)
            prefs.edit().putBoolean("user_consent_given", true).apply()
        } catch (e: Exception) {
            // 忽略错误
        }
    }

    private fun navigateToMain() {
        try {
            val intent = Intent(this, MainActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
        } catch (e: Exception) {
            // If main activity fails, just finish
        }
        finish()
    }
}
