package com.gomoku.client.ads

import android.content.Context
import java.io.File
import java.io.FileNotFoundException

/**
 * Simple manager for hide ads functionality.
 * Uses file-based storage instead of SharedPreferences to avoid network issues.
 */
object HideAdsManager {
    private const val HIDE_ADS_DURATION_MS = 2 * 60 * 60 * 1000L // 2 hours
    private const val FILE_NAME = "hide_ads_until.txt"

    private var cache: Long = -1L
    private var file: File? = null

    fun init(context: Context) {
        if (file == null) {
            file = File(context.filesDir, FILE_NAME)
            // Load from file on init
            loadFromFile()
        }
    }

    fun isInitialized(): Boolean = file != null

    private fun loadFromFile() {
        if (file == null) return
        try {
            cache = file?.readText()?.toLongOrNull() ?: 0L
        } catch (e: FileNotFoundException) {
            cache = 0L
        } catch (e: Exception) {
            cache = 0L
        }
    }

    private fun saveToFile(value: Long) {
        try {
            file?.writeText(value.toString())
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    var hideAdsUntil: Long
        get() = cache
        set(value) {
            cache = value
            saveToFile(value)
        }

    val isAdsHidden: Boolean
        get() = hideAdsUntil > System.currentTimeMillis()

    fun getHideAdsRemainingTime(): Long {
        val remaining = hideAdsUntil - System.currentTimeMillis()
        return if (remaining > 0) remaining else 0L
    }

    fun setHideAdsForDuration() {
        hideAdsUntil = System.currentTimeMillis() + HIDE_ADS_DURATION_MS
    }
}
