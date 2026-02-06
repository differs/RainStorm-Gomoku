package com.gomoku.client.test

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Rect
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.core.graphics.center
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 视觉测试助手
 *
 * 功能:
 * - 识别当前屏幕
 * - 查找UI元素
 * - 执行点击操作
 * - 等待特定界面
 */
class VisualTestHelper(private val activity: Activity) {

    private val textRecognition = TextRecognitionHelper()
    private var lastScreenshot: Bitmap? = null
    private var lastRecognizedText: List<TextElement>? = null

    // 屏幕类型关键词
    private val screenKeywords = mapOf(
        ScreenType.SPLASH to listOf("loading", "gomoku", "rainstorm"),
        ScreenType.KEY_GENERATION to listOf("key", "generate", "identity", "biometric"),
        ScreenType.MENU to listOf("play", "online", "local", "settings"),
        ScreenType.CONNECTION to listOf("connecting", "handshake", "connected"),
        ScreenType.MATCHMAKING to listOf("waiting", "searching", "match", "opponent"),
        ScreenType.GAME to listOf("turn", "black", "white", "resign"),
        ScreenType.GAME_OVER to listOf("game over", "win", "lose", "draw"),
        ScreenType.SPECTATOR to listOf("spectator", "watching")
    )

    /**
     * 捕获当前屏幕
     */
    suspend fun captureScreen(): Bitmap? {
        return ScreenshotHelper.takeScreenshot(activity).also {
            lastScreenshot = it
        }
    }

    /**
     * 识别屏幕中的文本
     */
    suspend fun recognizeText(bitmap: Bitmap? = lastScreenshot): List<TextElement> {
        val target = bitmap ?: captureScreen() ?: return emptyList()

        return textRecognition.recognizeText(target).also {
            lastRecognizedText = it
        }
    }

    /**
     * 查找特定文本
     */
    suspend fun findText(
        target: String,
        bitmap: Bitmap? = lastScreenshot,
        ignoreCase: Boolean = true
    ): List<TextElement> {
        val source = bitmap ?: captureScreen() ?: return emptyList()
        return textRecognition.findText(source, target, ignoreCase)
    }

    /**
     * 查找最近的文本
     */
    suspend fun findNearestText(
        target: String,
        nearPoint: Pair<Int, Int>,
        bitmap: Bitmap? = lastScreenshot
    ): TextElement? {
        val source = bitmap ?: captureScreen() ?: return null
        return textRecognition.findNearestText(source, target, nearPoint)
    }

    /**
     * 识别当前屏幕类型
     */
    suspend fun recognizeScreen(): ScreenType {
        val text = recognizeText()
        val textString = text.joinToString(" ") { it.text.lowercase() }

        for ((type, keywords) in screenKeywords) {
            for (keyword in keywords) {
                if (keyword.lowercase() in textString) {
                    return type
                }
            }
        }

        return ScreenType.UNKNOWN
    }

    /**
     * 等待特定屏幕
     */
    suspend fun waitForScreen(
        targetScreen: ScreenType,
        timeoutSeconds: Int = 30
    ): Boolean {
        val startTime = System.currentTimeMillis()

        while (System.currentTimeMillis() - startTime < timeoutSeconds * 1000L) {
            val currentScreen = recognizeScreen()
            if (currentScreen == targetScreen) {
                return true
            }
            kotlinx.coroutines.delay(500)
        }

        return false
    }

    /**
     * 查找并点击文本
     */
    suspend fun tapText(
        target: String,
        bitmap: Bitmap? = lastScreenshot,
        ignoreCase: Boolean = true
    ): Boolean {
        val elements = findText(target, bitmap, ignoreCase)

        if (elements.isEmpty()) {
            return false
        }

        // 点击第一个匹配的元素
        val element = elements.first()
        element.boundingBox?.let { rect ->
            val center = rect.center()
            if (center != null) {
                return tapAt(center.first, center.second)
            }
        }

        return false
    }

    /**
     * 点击指定坐标
     */
    fun tapAt(x: Int, y: Int): Boolean {
        return try {
            val downTime = System.currentTimeMillis()
            val eventTime = System.currentTimeMillis()

            val event = MotionEvent.obtain(
                downTime,
                eventTime,
                MotionEvent.ACTION_DOWN,
                x.toFloat(),
                y.toFloat(),
                0
            )
            event.action = MotionEvent.ACTION_UP
            activity.dispatchTouchEvent(event)
            event.recycle()

            true
        } catch (e: Exception) {
            e.printStackTrace()
            false
        }
    }

    /**
     * 点击屏幕中央
     */
    fun tapCenter(): Boolean {
        val decorView = activity.window.decorView
        val centerX = decorView.width / 2
        val centerY = decorView.height / 2
        return tapAt(centerX, centerY)
    }

    /**
     * 点击棋盘区域
     */
    suspend fun tapOnBoard(
        row: Int = 7,
        col: Int = 7,
        boardSize: Int = 15
    ): Boolean {
        val screen = captureScreen() ?: return false

        val boardRegion = ScreenRegions.getBoardRegion(
            screen.width,
            screen.height
        )

        val cellWidth = boardRegion.width() / boardSize
        val cellHeight = boardRegion.height() / boardSize

        val x = boardRegion.left + col * cellWidth + cellWidth / 2
        val y = boardRegion.top + row * cellHeight + cellHeight / 2

        return tapAt(x, y)
    }

    /**
     * 获取游戏状态信息
     */
    suspend fun getGameInfo(): GameInfo {
        val text = recognizeText()
        val textString = text.joinToString(" ") { it.text.lowercase() }

        val info = GameInfo()

        // 识别回合
        when {
            "your turn" in textString || "turn: black" in textString -> {
                info.currentTurn = "black"
                info.isMyTurn = true
            }
            "opponent's turn" in textString || "turn: white" in textString -> {
                info.currentTurn = "white"
                info.isMyTurn = false
            }
        }

        // 识别步数
        text.find { it.text.matches(Regex("^\\d+$")) }?.let {
            info.moveNumber = it.text.toIntOrNull()
        }

        // 识别游戏结束
        if (textString.contains("game over") ||
            textString.contains("win") ||
            textString.contains("lose")) {
            info.isGameOver = true
        }

        return info
    }

    /**
     * 截图并保存到文件 (调试用)
     */
    suspend fun saveScreenshot(filename: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val screenshot = captureScreen() ?: return@withContext false

                val path = activity.filesDir.absolutePath
                val file = java.io.File("$path/$filename.png")

                java.io.FileOutputStream(file).use { out ->
                    screenshot.compress(Bitmap.CompressFormat.PNG, 100, out)
                }

                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        }
    }

    /**
     * 释放资源
     */
    fun close() {
        textRecognition.close()
        lastScreenshot?.recycle()
        lastScreenshot = null
        lastRecognizedText = null
    }
}

/**
 * 屏幕类型
 */
enum class ScreenType {
    SPLASH,
    KEY_GENERATION,
    MENU,
    CONNECTION,
    MATCHMAKING,
    GAME,
    GAME_OVER,
    SPECTATOR,
    UNKNOWN
}

/**
 * 游戏状态信息
 */
data class GameInfo(
    var currentTurn: String? = null,
    var isMyTurn: Boolean = false,
    var moveNumber: Int? = null,
    var isGameOver: Boolean = false,
    var winner: String? = null
) {
    val isBlackTurn: Boolean
        get() = currentTurn == "black"

    val isWhiteTurn: Boolean
        get() = currentTurn == "white"

    val status: String
        get() = when {
            isGameOver -> "Game Over"
            isMyTurn -> "Your Turn"
            else -> "Opponent's Turn"
        }
}
