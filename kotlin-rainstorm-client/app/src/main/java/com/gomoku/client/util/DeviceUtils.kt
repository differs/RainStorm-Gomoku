package com.gomoku.client.util

import android.content.Context
import android.os.Build
import android.provider.Settings

/**
 * 设备工具类
 * 用于获取设备标识和版本信息
 */
object DeviceUtils {
    
    /**
     * 获取设备唯一标识 (Android ID)
     * 符合隐私要求，可用于设备标识
     */
    fun getDeviceId(context: Context): String {
        return Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ANDROID_ID
        ) ?: "unknown"
    }
    
    /**
     * 获取应用版本名称
     */
    fun getAppVersion(context: Context): String {
        return try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            packageInfo.versionName ?: "1.0.0"
        } catch (e: Exception) {
            "1.0.0"
        }
    }
    
    /**
     * 获取应用版本号
     */
    fun getAppVersionCode(context: Context): Long {
        return try {
            val packageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packageInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode.toLong()
            }
        } catch (e: Exception) {
            1L
        }
    }
    
    /**
     * 获取操作系统版本字符串
     * 例如: "15 (API 35)"
     */
    fun getOsVersion(): String {
        return "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"
    }
    
    /**
     * 获取 SDK 版本
     */
    fun getSdkVersion(): Int {
        return Build.VERSION.SDK_INT
    }
    
    /**
     * 获取设备型号
     */
    fun getDeviceModel(): String {
        return Build.MODEL
    }
    
    /**
     * 获取设备制造商
     */
    fun getDeviceManufacturer(): String {
        return Build.MANUFACTURER
    }
    
    /**
     * 获取完整设备信息 (用于调试)
     */
    fun getDeviceInfo(): String {
        return buildString {
            appendLine("Manufacturer: ${Build.MANUFACTURER}")
            appendLine("Model: ${Build.MODEL}")
            appendLine("OS: ${Build.VERSION.RELEASE}")
            appendLine("SDK: ${Build.VERSION.SDK_INT}")
            appendLine("Device: ${Build.DEVICE}")
            appendLine("Product: ${Build.PRODUCT}")
        }
    }
}
