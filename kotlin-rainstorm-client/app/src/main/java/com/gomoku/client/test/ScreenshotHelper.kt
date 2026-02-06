package com.gomoku.client.test

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.View
import android.view.Window
import android.view.WindowManager
import androidx.core.graphics.applyCanvas
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 屏幕截图工具
 *
 * 功能:
 * - 获取Activity截图
 * - 获取DecorView截图
 * - 截图质量控制
 */
object ScreenshotHelper {

    /**
     * 获取Activity的完整截图
     */
    suspend fun takeScreenshot(activity: Activity): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val window = activity.window
            val decorView = window.decorView
            val rootView = decorView.rootView

            val bitmap = Bitmap.createBitmap(
                rootView.width,
                rootView.height,
                Bitmap.Config.ARGB_8888
            )

            Canvas(bitmap).applyCanvas {
                rootView.draw(this)
            }

            bitmap
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * 获取指定View的截图
     */
    suspend fun takeViewScreenshot(view: View): Bitmap? = withContext(Dispatchers.IO) {
        try {
            if (view.width <= 0 || view.height <= 0) {
                return@withContext null
            }

            val bitmap = Bitmap.createBitmap(
                view.width,
                view.height,
                Bitmap.Config.ARGB_8888
            )

            Canvas(bitmap).applyCanvas {
                view.draw(this)
            }

            bitmap
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * 获取带标记的截图 (用于调试)
     */
    suspend fun takeAnnotatedScreenshot(
        activity: Activity,
        annotations: List<ScreenAnnotation>
    ): Bitmap? = withContext(Dispatchers.IO) {
        try {
            val screenshot = takeScreenshot(activity) ?: return@withContext null

            if (annotations.isEmpty()) {
                return@withContext screenshot
            }

            // 创建可编辑的副本
            val annotatedBitmap = screenshot.copy(Bitmap.Config.ARGB_8888, true)
            val canvas = Canvas(annotatedBitmap)

            // 绘制标注
            val paint = Paint().apply {
                color = android.graphics.Color.RED
                style = Paint.Style.STROKE
                strokeWidth = 4f
                textSize = 32f
            }

            for ((index, annotation) in annotations.withIndex()) {
                annotation.boundingBox?.let { rect ->
                    // 绘制矩形框
                    canvas.drawRect(rect, paint)

                    // 绘制标签
                    canvas.drawText(
                        "${index + 1}. ${annotation.label}",
                        rect.left.toFloat(),
                        rect.top.toFloat() - 8f,
                        paint
                    )
                }
            }

            annotatedBitmap
        } catch (e: Exception) {
            e.printStackTrace()
            null
        }
    }

    /**
     * 截取特定区域
     */
    fun cropBitmap(source: Bitmap, rect: Rect): Bitmap {
        return try {
            Bitmap.createBitmap(
                source,
                rect.left.coerceAtLeast(0),
                rect.top.coerceAtLeast(0),
                rect.width().coerceAtMost(source.width - rect.left),
                rect.height().coerceAtMost(source.height - rect.top)
            )
        } catch (e: Exception) {
            source
        }
    }

    /**
     * 缩放Bitmap
     */
    fun scaleBitmap(source: Bitmap, maxWidth: Int, maxHeight: Int): Bitmap {
        val widthRatio = maxWidth.toFloat() / source.width
        val heightRatio = maxHeight.toFloat() / source.height
        val ratio = minOf(widthRatio, heightRatio)

        if (ratio >= 1f) return source

        val newWidth = (source.width * ratio).toInt()
        val newHeight = (source.height * ratio).toInt()

        return Bitmap.createScaledBitmap(source, newWidth, newHeight, true)
    }
}

/**
 * 屏幕标注
 */
data class ScreenAnnotation(
    val label: String,
    val boundingBox: Rect? = null,
    val confidence: Float? = null
)

/**
 * 区域坐标提供者
 */
interface RegionProvider {
    fun getRegion(screenType: String): Rect?
}

/**
 * 预定义区域 (基于常见屏幕布局)
 */
object ScreenRegions {

    /**
     * 棋盘区域 (根据屏幕尺寸动态计算)
     */
    fun getBoardRegion(screenWidth: Int, screenHeight: Int): Rect {
        val topOffset = (screenHeight * 0.12).toInt()
        val bottomOffset = (screenHeight * 0.85).toInt()
        val leftOffset = (screenWidth * 0.08).toInt()
        val rightOffset = (screenWidth * 0.92).toInt()

        return Rect(
            leftOffset,
            topOffset,
            rightOffset,
            bottomOffset
        )
    }

    /**
     * 菜单按钮区域
     */
    fun getMenuButtonRegion(screenWidth: Int, screenHeight: Int): List<Rect> {
        val buttonWidth = (screenWidth * 0.6).toInt()
        val buttonHeight = (screenHeight * 0.08).toInt()
        val startY = (screenHeight * 0.3).toInt()
        val spacing = (screenHeight * 0.12).toInt()

        return listOf(
            Rect(
                (screenWidth - buttonWidth) / 2,
                startY,
                (screenWidth + buttonWidth) / 2,
                startY + buttonHeight
            ),
            Rect(
                (screenWidth - buttonWidth) / 2,
                startY + spacing,
                (screenWidth + buttonWidth) / 2,
                startY + spacing + buttonHeight
            ),
            Rect(
                (screenWidth - buttonWidth) / 2,
                startY + spacing * 2,
                (screenWidth + buttonWidth) / 2,
                startY + spacing * 2 + buttonHeight
            )
        )
    }

    /**
     * 顶部状态栏区域
     */
    fun getStatusBarRegion(screenWidth: Int, screenHeight: Int): Rect {
        return Rect(0, 0, screenWidth, (screenHeight * 0.06).toInt())
    }

    /**
     * 底部导航区域
     */
    fun getNavigationRegion(screenWidth: Int, screenHeight: Int): Rect {
        return Rect(0, (screenHeight * 0.95).toInt(), screenWidth, screenHeight)
    }
}
