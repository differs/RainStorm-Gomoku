package com.gomoku.client.vision

import android.graphics.Bitmap
import android.graphics.Color
import android.util.Log

/**
 * 棋盘视觉分析器
 */
class SimpleBoardAnalyzer {

    companion object {
        private const val TAG = "SimpleBoardAnalyzer"
        private const val BOARD_SIZE = 15
        // 棋子半径占格子大小的比例
        private const val STONE_RATIO = 0.40f
        // 检测阈值：棋子颜色与背景差异必须大于此值
        private const val STONE_THRESHOLD = 80
    }

    fun analyzeBoard(bitmap: Bitmap): AnalysisResult {
        return analyzeBoardSimple(bitmap)
    }

    fun analyzeBoardSimple(bitmap: Bitmap): AnalysisResult {
        val width = bitmap.width
        val height = bitmap.height
        val cellSize = minOf(width, height) / BOARD_SIZE
        val stoneRadius = (cellSize * STONE_RATIO).toInt()

        var blackCount = 0
        var whiteCount = 0
        var detectedCount = 0

        // 获取背景颜色（使用棋盘边缘区域）
        val bgColor = getBackgroundColor(bitmap, width, height)

        for (y in 0 until BOARD_SIZE) {
            for (x in 0 until BOARD_SIZE) {
                val centerX = (x * cellSize + cellSize / 2).toInt()
                val centerY = (y * cellSize + cellSize / 2).toInt()

                if (centerX < width && centerY < height) {
                    val diff = getColorDiff(bitmap, centerX, centerY, stoneRadius, bgColor)
                    
                    if (diff > STONE_THRESHOLD) {
                        detectedCount++
                        val color = getStoneColor(bitmap, centerX, centerY, stoneRadius, bgColor)
                        if (color == "black") blackCount++ else whiteCount++
                    }
                }
            }
        }

        Log.d(TAG, "Detected: black=$blackCount, white=$whiteCount, total=$detectedCount")

        return AnalysisResult(
            success = true,
            boardDetected = true,
            blackCount = blackCount,
            whiteCount = whiteCount,
            total = blackCount + whiteCount,
            confidence = if (blackCount + whiteCount > 0) 0.85 else 0.5
        )
    }

    fun quickAnalyze(bitmap: Bitmap): QuickResult {
        val width = bitmap.width
        val height = bitmap.height
        val cellSize = minOf(width, height) / BOARD_SIZE
        val stoneRadius = (cellSize * STONE_RATIO).toInt()
        val bgColor = getBackgroundColor(bitmap, width, height)

        var blackCount = 0
        var whiteCount = 0

        // 检测更多区域以提高准确率
        for (y in 0 until BOARD_SIZE) {
            for (x in listOf(3, 5, 7, 9, 11)) {
                if (x >= BOARD_SIZE) continue
                val centerX = (x * cellSize + cellSize / 2).toInt()
                val centerY = (y * cellSize + cellSize / 2).toInt()

                if (centerX < width && centerY < height) {
                    val diff = getColorDiff(bitmap, centerX, centerY, stoneRadius, bgColor)
                    if (diff > STONE_THRESHOLD) {
                        val color = getStoneColor(bitmap, centerX, centerY, stoneRadius, bgColor)
                        if (color == "black") blackCount++ else whiteCount++
                    }
                }
            }
        }

        return QuickResult(blackCount, whiteCount, blackCount + whiteCount > 0)
    }

    /**
     * 获取背景颜色
     */
    private fun getBackgroundColor(bitmap: Bitmap, width: Int, height: Int): Int {
        // 使用左上角区域作为背景采样
        val sampleSize = minOf(width, height) / 10
        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        var count = 0

        for (y in 0 until sampleSize) {
            for (x in 0 until sampleSize) {
                val pixel = bitmap.getPixel(x, y)
                sumR += Color.red(pixel)
                sumG += Color.green(pixel)
                sumB += Color.blue(pixel)
                count++
            }
        }

        return Color.rgb(
            (sumR / count).toInt(),
            (sumG / count).toInt(),
            (sumB / count).toInt()
        )
    }

    /**
     * 计算中心区域与背景的颜色差异
     */
    private fun getColorDiff(bitmap: Bitmap, centerX: Int, centerY: Int, radius: Int, bgColor: Int): Int {
        var sumDiff = 0
        var count = 0

        val bgR = Color.red(bgColor)
        val bgG = Color.green(bgColor)
        val bgB = Color.blue(bgColor)

        for (dy in -radius..radius) {
            for (dx in -radius..radius) {
                if (dx * dx + dy * dy <= radius * radius) {
                    val nx = centerX + dx
                    val ny = centerY + dy
                    if (nx >= 0 && nx < bitmap.width && ny >= 0 && ny < bitmap.height) {
                        val pixel = bitmap.getPixel(nx, ny)
                        sumDiff += kotlin.math.abs(Color.red(pixel) - bgR)
                        sumDiff += kotlin.math.abs(Color.green(pixel) - bgG)
                        sumDiff += kotlin.math.abs(Color.blue(pixel) - bgB)
                        count++
                    }
                }
            }
        }

        return if (count == 0) 0 else sumDiff / count
    }

    /**
     * 判断棋子颜色
     */
    private fun getStoneColor(bitmap: Bitmap, centerX: Int, centerY: Int, radius: Int, bgColor: Int): String {
        val avgBrightness = getBrightness(bitmap, centerX, centerY, radius)
        val bgBrightness = (Color.red(bgColor) + Color.green(bgColor) + Color.blue(bgColor)) / 3

        // 黑子比背景暗，白子比背景亮
        return if (avgBrightness < bgBrightness * 0.7) "black" else "white"
    }

    /**
     * 获取中心区域平均亮度
     */
    private fun getBrightness(bitmap: Bitmap, centerX: Int, centerY: Int, radius: Int): Int {
        var sumR = 0L
        var sumG = 0L
        var sumB = 0L
        var count = 0

        for (dy in -radius..radius) {
            for (dx in -radius..radius) {
                if (dx * dx + dy * dy <= radius * radius) {
                    val nx = centerX + dx
                    val ny = centerY + dy
                    if (nx >= 0 && nx < bitmap.width && ny >= 0 && ny < bitmap.height) {
                        val pixel = bitmap.getPixel(nx, ny)
                        sumR += Color.red(pixel)
                        sumG += Color.green(pixel)
                        sumB += Color.blue(pixel)
                        count++
                    }
                }
            }
        }

        return if (count == 0) 0 else ((sumR + sumG + sumB) / 3 / count).toInt()
    }
}

data class AnalysisResult(
    val success: Boolean,
    val boardDetected: Boolean,
    val blackCount: Int,
    val whiteCount: Int,
    val total: Int,
    val confidence: Double
)

data class QuickResult(
    val blackCount: Int,
    val whiteCount: Int,
    val hasStones: Boolean
)
