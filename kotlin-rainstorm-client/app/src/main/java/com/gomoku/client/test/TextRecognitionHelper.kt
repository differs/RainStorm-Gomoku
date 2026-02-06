package com.gomoku.client.test

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.view.View
import android.view.Window
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * ML Kit 文本识别工具
 *
 * 功能:
 * - 识别屏幕中的文本
 * - 定位文本位置
 * - 查找特定文本
 */
class TextRecognitionHelper {

    private val recognizer: TextRecognizer = TextRecognition.getClient(
        TextRecognizerOptions.DEFAULT_OPTIONS
    )

    /**
     * 识别图片中的所有文本
     */
    suspend fun recognizeText(bitmap: Bitmap): List<TextElement> {
        val inputImage = InputImage.fromBitmap(bitmap, 0)

        return suspendCancellableCoroutine { continuation ->
            recognizer.process(inputImage)
                .addOnSuccessListener { visionText ->
                    val elements = mutableListOf<TextElement>()

                    for (block in visionText.textBlocks) {
                        for (line in block.lines) {
                            for (element in line.elements) {
                                elements.add(
                                    TextElement(
                                        text = element.text,
                                        boundingBox = element.boundingBox,
                                        confidence = element.confidence
                                    )
                                )
                            }
                        }
                    }

                    continuation.resume(elements)
                }
                .addOnFailureListener { e ->
                    continuation.resumeWithException(e)
                }
        }
    }

    /**
     * 查找特定文本
     */
    suspend fun findText(bitmap: Bitmap, target: String, ignoreCase: Boolean = true): List<TextElement> {
        val allText = recognizeText(bitmap)
        val targetLower = target.lowercase()

        return allText.filter { element ->
            if (ignoreCase) {
                element.text.lowercase().contains(targetLower)
            } else {
                element.text.contains(target)
            }
        }
    }

    /**
     * 查找最近的文本元素
     */
    suspend fun findNearestText(
        bitmap: Bitmap,
        target: String,
        nearPoint: Pair<Int, Int>
    ): TextElement? {
        val matches = findText(bitmap, target)

        if (matches.isEmpty()) return null

        // 计算距离并返回最近的
        return matches.minByOrNull { element ->
            val center = element.boundingBox?.center()
            if (center != null) {
                val dx = center.x - nearPoint.first
                val dy = center.y - nearPoint.second
                (dx * dx + dy * dy)
            } else {
                Int.MAX_VALUE
            }
        }
    }

    /**
     * 识别并高亮显示文本 (用于调试)
     */
    suspend fun recognizeWithDebug(bitmap: Bitmap): TextRecognitionResult {
        val elements = recognizeText(bitmap)

        // 创建带高亮的Bitmap
        val debugBitmap = bitmap.copy(Bitmap.Config.ARGB_8888, true)
        val canvas = Canvas(debugBitmap)
        val paint = Paint().apply {
            color = android.graphics.Color.RED
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }

        for (element in elements) {
            element.boundingBox?.let { rect ->
                canvas.drawRect(rect, paint)
            }
        }

        return TextRecognitionResult(
            elements = elements,
            debugBitmap = debugBitmap,
            textCount = elements.size
        )
    }

    /**
     * 释放资源
     */
    fun close() {
        recognizer.close()
    }
}

/**
 * 文本元素
 */
data class TextElement(
    val text: String,
    val boundingBox: Rect?,
    val confidence: Float?
) {
    val center: Pair<Int, Int>?
        get() = boundingBox?.center()

    val isEmpty: Boolean
        get() = text.isBlank()
}

/**
 * 文本识别结果
 */
data class TextRecognitionResult(
    val elements: List<TextElement>,
    val debugBitmap: Bitmap,
    val textCount: Int
) {
    val allText: String
        get() = elements.joinToString(" ") { it.text }

    fun find(target: String, ignoreCase: Boolean = true): List<TextElement> {
        val targetLower = target.lowercase()
        return elements.filter { element ->
            if (ignoreCase) {
                element.text.lowercase().contains(targetLower)
            } else {
                element.text.contains(target)
        }
    }
}
