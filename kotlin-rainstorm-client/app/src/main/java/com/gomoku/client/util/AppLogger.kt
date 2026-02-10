package com.gomoku.client.util

import android.content.Context
import android.util.Log
import com.gomoku.client.BuildConfig
import timber.log.Timber

/**
 * Gomoku 日志系统配置
 *
 * 功能:
 * 1. 自动添加 TAG
 * 2. 链路追踪 (从网络请求到UI的完整流程)
 * 3. 调试/发布分离
 * 4. 关键节点自动记录
 */
object AppLogger {

    private const val TAG = "Gomoku"
    private const val REQUEST_ID_KEY = "request_id"
    private const val GAME_ID_KEY = "game_id"

    private var requestCounter = 0

    fun init(context: Context) {
        if (BuildConfig.DEBUG) {
            Timber.plant(DebugTree(context))
        } else {
            Timber.plant(ReleaseTree())
        }
        Timber.tag(TAG).i("✅ AppLogger initialized")
        Timber.tag(TAG).d("📱 Device: ${android.os.Build.MODEL}")
        Timber.tag(TAG).d("📦 Version: ${context.packageManager.getPackageInfo(context.packageName, 0).versionName}")
    }

    /**
     * 生成新的请求ID，用于追踪完整链路
     */
    fun generateRequestId(): String {
        return "REQ-${System.currentTimeMillis()}-${++requestCounter}"
    }

    /**
     * 记录网络请求
     */
    fun logNetwork(requestId: String, direction: String, url: String, data: String? = null) {
        val emoji = if (direction == "SEND") "📤" else "📥"
        val type = if (direction == "SEND") "➡️ 发送" else "⬅️ 接收"
        Timber.tag("[$requestId]").d("$emoji $type: $url")
        data?.let { Timber.tag("[$requestId]").d("   数据: $it") }
    }

    /**
     * 记录游戏状态变化
     */
    fun logGame(gameId: String?, action: String, state: String) {
        Timber.tag(gameId ?: "GAME").d("🎮 $action: $state")
    }

    /**
     * 记录导航变化
     */
    fun logNav(from: String, to: String) {
        Timber.tag("NAV").d("🧭 $from ➡️ $to")
    }

    /**
     * 记录关键流程节点
     */
    fun logStep(stepId: String, location: String, message: String) {
        Timber.tag("[$stepId]").d("🔹 $location: $message")
    }

    /**
     * 记录开始
     */
    fun logStart(functionName: String) {
        Timber.tag("ENTER").d("⏺ $functionName")
    }

    /**
     * 记录结束
     */
    fun logEnd(functionName: String, result: String = "OK") {
        Timber.tag("EXIT").d("⏹ $functionName: $result")
    }

    /**
     * 记录错误
     */
    fun logError(functionName: String, error: String, throwable: Throwable? = null) {
        Timber.tag("ERROR").e("❌ $functionName: $error", throwable)
    }

    /**
     * 记录计时器
     */
    fun logTimer(operation: String, durationMs: Long) {
        val emoji = if (durationMs < 100) "⚡" else if (durationMs < 1000) "🕐" else "🐢"
        Timber.tag("TIMER").d("$emoji $operation: ${durationMs}ms")
    }

    /**
     * 记录状态快照
     */
    fun logState(tag: String, state: Any?) {
        Timber.tag("STATE[$tag]").d(state?.toString() ?: "null")
    }
}

/**
 * 调试版 Tree - 完整日志输出
 */
private class DebugTree(val context: Context) : Timber.DebugTree() {

    private val colors = mapOf(
        "ENTER" to "💚",
        "EXIT" to "💙",
        "NAV" to "🧭",
        "ERROR" to "❤️",
        "TIMER" to "⏱",
        "STATE" to "📋",
        "NET" to "🌐",
        "GAME" to "🎮"
    )

    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        val colorTag = tag?.substringBefore("]")?.replace("[", "")?.takeIf { it.isNotEmpty() } ?: ""
        val emoji = colors[colorTag] ?: "💬"

        val threadName = Thread.currentThread().name.take(8)
        val timestamp = System.currentTimeMillis().toString().takeLast(6)

        val formattedMessage = "$emoji [${timestamp}] [$threadName] ${tag ?: ""} $message"

        when (priority) {
            Log.ERROR, Log.WARN -> Log.println(priority, "Gomoku", "⚠️ $formattedMessage")
            else -> Log.d("Gomoku", formattedMessage)
        }

        super.log(priority, tag, message, t)
    }

    override fun createStackElementTag(element: StackTraceElement): String {
        val className = element.className.substringAfterLast(".")
        val methodName = element.methodName
        val lineNumber = element.lineNumber
        return "$className:$methodName($lineNumber)"
    }
}

/**
 * 发布版 Tree - 只记录重要日志
 */
private class ReleaseTree : Timber.Tree() {
    override fun log(priority: Int, tag: String?, message: String, t: Throwable?) {
        if (priority >= Log.WARN) {
            val logMessage = if (tag != null) "[$tag] $message" else message
            Log.println(priority, "Gomoku", "⚠️ $logMessage")
            t?.printStackTrace()
        }
    }
}

/**
 * 扩展属性 - 快速日志
 */
object LogExt {
    fun d(functionName: String, message: String) {
        Timber.tag("ENTER").d("⏺ $functionName: $message")
    }

    fun i(functionName: String, message: String) {
        Timber.tag("INFO").d("ℹ️ $functionName: $message")
    }

    fun w(functionName: String, message: String) {
        Timber.tag("WARN").d("⚠️ $functionName: $message")
    }

    fun e(functionName: String, message: String, throwable: Throwable? = null) {
        if (throwable != null) {
            Timber.tag("ERROR").e(throwable, "❌ $functionName: $message")
        } else {
            Timber.tag("ERROR").d("❌ $functionName: $message")
        }
    }
}

/**
 * 使用示例:
 *
 * // 1. 在 Application 中初始化
 * AppLogger.init(context)
 *
 * // 2. 记录函数调用
 * fun connect() {
 *     AppLogger.logStart("connect")
 *     // ... 业务代码
 *     AppLogger.logEnd("connect", "success")
 * }
 *
 * // 3. 追踪网络请求
 * val requestId = AppLogger.generateRequestId()
 * AppLogger.logNetwork(requestId, "SEND", "ws://server/ws")
 * // ...
 * AppLogger.logNetwork(requestId, "RECV", "game_start")
 *
 * // 4. 记录游戏状态
 * AppLogger.logGame(roomId, "MAKE_MOVE", "x=5, y=7")
 *
 * // 5. 快速日志
 * LogExt.d("onCreate", "activity created")
 */
