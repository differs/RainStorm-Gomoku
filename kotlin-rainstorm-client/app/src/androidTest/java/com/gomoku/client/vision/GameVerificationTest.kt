package com.gomoku.client.vision

import android.graphics.Bitmap
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * 棋盘视觉验证测试
 */
@RunWith(AndroidJUnit4::class)
class GameVerificationTest {

    companion object {
        private const val TAG = "GameVerificationTest"
    }

    private lateinit var analyzer: SimpleBoardAnalyzer
    private val testDir: File
        get() = File(InstrumentationRegistry.getInstrumentation().targetContext.filesDir, "test_screenshots")

    @Before
    fun setUp() {
        analyzer = SimpleBoardAnalyzer()
        testDir.mkdirs()
        Log.d(TAG, "Test setup complete")
    }

    @Test
    fun testEmptyBoardAnalysis() {
        Log.d(TAG, "Testing empty board...")

        val emptyBoard = createTestBitmap(900, 900, emptyList(), emptyList())
        val result = analyzer.analyzeBoardSimple(emptyBoard)

        assertTrue("Analysis should succeed", result.success)
        assertEquals("No stones", 0, result.total)
        assertEquals("No black", 0, result.blackCount)
        assertEquals("No white", 0, result.whiteCount)
        Log.d(TAG, "Empty board test passed")
    }

    @Test
    fun testSingleBlackStone() {
        Log.d(TAG, "Testing single black stone...")

        val board = createTestBitmap(900, 900, listOf(Pair(300, 300)), emptyList())
        val result = analyzer.analyzeBoardSimple(board)

        assertTrue("Analysis should succeed", result.success)
        Log.d(TAG, "Single black: black=${result.blackCount}, white=${result.whiteCount}")
    }

    @Test
    fun testMultipleStones() {
        Log.d(TAG, "Testing multiple stones...")

        val blackPositions = listOf(
            Pair(200, 200), Pair(300, 200), Pair(400, 200),
            Pair(200, 300), Pair(400, 300)
        )
        val whitePositions = listOf(
            Pair(250, 250), Pair(350, 250), Pair(450, 250),
            Pair(250, 350), Pair(350, 350)
        )

        val board = createTestBitmap(900, 900, blackPositions, whitePositions)
        val result = analyzer.analyzeBoardSimple(board)

        assertTrue("Analysis should succeed", result.success)
        Log.d(TAG, "Multiple: black=${result.blackCount}, white=${result.whiteCount}")

        assertTrue("Should detect black stones", result.blackCount >= 2)
        assertTrue("Should detect white stones", result.whiteCount >= 3)
    }

    @Test
    fun testQuickAnalyze() {
        Log.d(TAG, "Testing quick analyze...")

        val board = createTestBitmap(900, 900, listOf(Pair(300, 300), Pair(350, 350)), listOf(Pair(325, 325)))
        val quick = analyzer.quickAnalyze(board)

        assertTrue("Should detect stones", quick.hasStones)
        Log.d(TAG, "Quick: black=${quick.blackCount}, white=${quick.whiteCount}")
    }

    // ============ 辅助方法 ============

    private fun createTestBitmap(
        width: Int,
        height: Int,
        blackStones: List<Pair<Int, Int>>,
        whiteStones: List<Pair<Int, Int>>
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        val paint = android.graphics.Paint().apply { isAntiAlias = true }

        // 木纹背景
        canvas.drawColor(0xFFE0C080.toInt())

        // 绘制网格
        val cellSize = width / 15
        paint.color = 0xFF8B4513.toInt()
        paint.strokeWidth = 2f
        for (i in 0 until 15) {
            val pos = i * cellSize + cellSize / 2
            canvas.drawLine(pos.toFloat(), cellSize / 2f, pos.toFloat(), (height - cellSize / 2).toFloat(), paint)
            canvas.drawLine(cellSize / 2f, pos.toFloat(), (width - cellSize / 2).toFloat(), pos.toFloat(), paint)
        }

        // 黑子
        paint.color = 0xFF000000.toInt()
        blackStones.forEach { (x, y) ->
            canvas.drawCircle(x.toFloat(), y.toFloat(), cellSize * 0.42f, paint)
        }

        // 白子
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
