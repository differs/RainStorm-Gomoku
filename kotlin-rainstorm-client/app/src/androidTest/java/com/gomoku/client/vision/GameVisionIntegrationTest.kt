package com.gomoku.client.vision

import android.graphics.Bitmap
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 棋盘视觉集成测试
 */
@RunWith(AndroidJUnit4::class)
class GameVisionIntegrationTest {

    companion object {
        private const val TAG = "GameVisionIntegration"
    }

    private lateinit var analyzer: SimpleBoardAnalyzer

    @Before
    fun setUp() {
        analyzer = SimpleBoardAnalyzer()
        Log.d(TAG, "Setup complete")
    }

    @Test
    fun testGameStart() {
        Log.d(TAG, "=== Test: Game Start ===")
        val board = createTestBoard(emptyList(), emptyList())
        val result = analyzer.analyzeBoardSimple(board)
        assertTrue("Success", result.success)
        assertEquals("No stones", 0, result.total)
        Log.d(TAG, "Game start passed")
    }

    @Test
    fun testFirstMove() {
        Log.d(TAG, "=== Test: First Move ===")
        val board = createTestBoard(listOf(Pair(7, 7)), emptyList())
        val result = analyzer.analyzeBoardSimple(board)
        assertTrue("Success", result.success)
        Log.d(TAG, "First move: black=${result.blackCount}")
    }

    @Test
    fun testMultipleMoves() {
        Log.d(TAG, "=== Test: Multiple Moves ===")
        val black = listOf(Pair(7, 7), Pair(6, 7), Pair(8, 7), Pair(5, 7))
        val white = listOf(Pair(7, 6), Pair(6, 6), Pair(8, 6))
        val board = createTestBoard(black, white)
        val result = analyzer.analyzeBoardSimple(board)
        assertTrue("Success", result.success)
        Log.d(TAG, "Multiple: black=${result.blackCount}, white=${result.whiteCount}")
        assertTrue("Balanced", kotlin.math.abs(result.blackCount - result.whiteCount) <= 2)
    }

    @Test
    fun testQuickAnalyze() {
        Log.d(TAG, "=== Test: Quick Analyze ===")
        // 使用中心区域 (7,7) 的位置
        val board = createTestBoard(listOf(Pair(7, 7), Pair(6, 7)), emptyList())
        val quick = analyzer.quickAnalyze(board)
        assertTrue("Has stones", quick.hasStones)
        Log.d(TAG, "Quick: black=${quick.blackCount}")
    }

    @Test
    fun testEdgeCases() {
        Log.d(TAG, "=== Test: Edge Cases ===")
        // 测试只有白子的情况
        val onlyWhite = createTestBoard(emptyList(), listOf(Pair(7, 7)))
        assertTrue("Success", analyzer.analyzeBoardSimple(onlyWhite).success)

        // 测试很多棋子 - 使用更多中心区域的位置
        val blackList = mutableListOf<Pair<Int, Int>>()
        val whiteList = mutableListOf<Pair<Int, Int>>()
        for (i in 3..11) {
            blackList.add(Pair(i, i))
            if (i < 11) whiteList.add(Pair(i + 1, i))
        }
        val many = createTestBoard(blackList, whiteList)
        val result = analyzer.analyzeBoardSimple(many)
        Log.d(TAG, "Edge cases: total=${result.total}")
        assertTrue("Success", result.success)
        Log.d(TAG, "Edge cases passed")
    }

    // ============ 辅助方法 ============

    private fun createTestBoard(blackStones: List<Pair<Int, Int>>, whiteStones: List<Pair<Int, Int>>): Bitmap {
        val width = 900
        val height = 900
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val paint = android.graphics.Paint().apply { isAntiAlias = true }

        canvas.drawColor(0xFFE0C080.toInt())
        val cellSize = width / 15
        paint.color = 0xFF8B4513.toInt()
        paint.strokeWidth = 2f
        for (i in 0 until 15) {
            val pos = i * cellSize + cellSize / 2
            canvas.drawLine(pos.toFloat(), cellSize / 2f, pos.toFloat(), (height - cellSize / 2).toFloat(), paint)
            canvas.drawLine(cellSize / 2f, pos.toFloat(), (width - cellSize / 2).toFloat(), pos.toFloat(), paint)
        }

        paint.color = 0xFF000000.toInt()
        blackStones.forEach { (x, y) -> canvas.drawCircle(x.toFloat(), y.toFloat(), cellSize * 0.42f, paint) }

        paint.color = 0xFFFFFFFF.toInt()
        whiteStones.forEach { (x, y) ->
            canvas.drawCircle(x.toFloat(), y.toFloat(), cellSize * 0.42f, paint)
            paint.style = android.graphics.Paint.Style.STROKE
            paint.strokeWidth = 2f
            paint.color = 0xFFCCCCCC.toInt()
            canvas.drawCircle(x.toFloat(), y.toFloat(), cellSize * 0.42f, paint)
            paint.style = android.graphics.Paint.Style.FILL
            paint.color = 0xFFFFFFFF.toInt()
        }

        return bitmap
    }
}
