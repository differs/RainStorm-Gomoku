package com.gomoku.client.utils

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.test.platform.app.InstrumentationRegistry

/**
 * 网络控制工具类
 * 用于模拟各种网络场景
 */
object NetworkUtils {

    private val context: Context
        get() = InstrumentationRegistry.getInstrumentation().targetContext

    private val connectivityManager: ConnectivityManager
        get() = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager

    /**
     * 断开网络连接（通过ADB）
     */
    fun disconnectNetwork() {
        exec("adb shell svc wifi disable")
        exec("adb shell svc data disable")
        waitFor(500)
    }

    /**
     * 恢复网络连接
     */
    fun reconnectNetwork() {
        exec("adb shell svc wifi enable")
        exec("adb shell svc data enable")
        waitFor(1000)
    }

    /**
     * 检查网络是否可用
     */
    fun checkNetworkAvailable(): Boolean {
        val network = connectivityManager.activeNetwork
        val capabilities = connectivityManager.getNetworkCapabilities(network)
        return capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
    }

    /**
     * 获取当前网络类型
     */
    fun getNetworkType(): String {
        val network = connectivityManager.activeNetwork ?: return "None"
        val capabilities = connectivityManager.getNetworkCapabilities(network) ?: return "None"

        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WiFi"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Cellular"
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "Ethernet"
            else -> "Unknown"
        }
    }

    private fun waitFor(millis: Long) {
        Thread.sleep(millis)
    }

    private fun exec(command: String): String {
        return try {
            val process = Runtime.getRuntime().exec(command)
            process.waitFor()
            process.inputStream.bufferedReader().readText().trim()
        } catch (e: Exception) {
            ""
        }
    }
}
