package com.gomoku.client.util

import android.content.Context
import com.gomoku.client.data.model.ConsentVersions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.InputStreamReader

/**
 * 同意配置加载器
 * 从 assets 目录加载版本配置
 */
object ConsentConfigLoader {
    
    private const val CONFIG_FILE = "consent_config.json"
    
    /**
     * 异步加载配置
     */
    suspend fun loadVersions(context: Context): ConsentVersions = withContext(Dispatchers.IO) {
        try {
            context.assets.open(CONFIG_FILE).use { inputStream ->
                InputStreamReader(inputStream).use { reader ->
                    val json = kotlinx.serialization.json.Json {
                        ignoreUnknownKeys = true
                        encodeDefaults = true
                    }
                    json.decodeFromString<ConsentVersions>(reader.readText())
                }
            }
        } catch (e: Exception) {
            // 返回默认配置
            ConsentVersions.default()
        }
    }
    
    /**
     * 同步加载配置 (仅在非 Compose 上下文中使用)
     */
    fun loadVersionsSync(context: Context): ConsentVersions {
        return try {
            context.assets.open(CONFIG_FILE).use { inputStream ->
                InputStreamReader(inputStream).use { reader ->
                    val json = kotlinx.serialization.json.Json {
                        ignoreUnknownKeys = true
                        encodeDefaults = true
                    }
                    json.decodeFromString<ConsentVersions>(reader.readText())
                }
            }
        } catch (e: Exception) {
            ConsentVersions.default()
        }
    }
}
