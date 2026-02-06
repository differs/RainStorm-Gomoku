package com.gomoku.client.test

import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * 视觉测试Activity
 *
 * 用于手动触发自动化测试
 */
class VisualTestActivity : AppCompatActivity() {

    private lateinit var testRunner: AutomatedTestRunner
    private lateinit var logView: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }

        logView = TextView(this).apply {
            text = "点击按钮开始测试\n"
            setPadding(16, 16, 16, 16)
        }

        val scrollView = ScrollView(this).apply {
            addView(logView)
        }

        val runButton = Button(this).apply {
            text = "运行完整测试"
            setOnClickListener {
                runAllTests()
            }
        }

        val keyButton = Button(this).apply {
            text = "测试密钥生成"
            setOnClickListener {
                testKeyGeneration()
            }
        }

        val matchButton = Button(this).apply {
            text = "测试快速匹配"
            setOnClickListener {
                testMatchmaking()
            }
        }

        val gameButton = Button(this).apply {
            text = "测试游戏进行"
            setOnClickListener {
                testGameplay()
            }
        }

        layout.addView(runButton)
        layout.addView(keyButton)
        layout.addView(matchButton)
        layout.addView(gameButton)
        layout.addView(scrollView)

        setContentView(layout)

        testRunner = AutomatedTestRunner(this)
    }

    private fun log(message: String) {
        runOnUiThread {
            logView.append(message + "\n")
        }
    }

    private fun runAllTests() {
        CoroutineScope(Dispatchers.Main).launch {
            log("开始完整测试...")

            testRunner.runFullTest()

            val results = testRunner.getResults()
            log("\n测试结果:")
            for (result in results) {
                log("${if (result.passed) "✓" else "✗"} ${result.name}: ${result.note}")
            }
        }
    }

    private fun testKeyGeneration() {
        CoroutineScope(Dispatchers.Main).launch {
            log("测试密钥生成...")
            // 实现测试逻辑
        }
    }

    private fun testMatchmaking() {
        CoroutineScope(Dispatchers.Main).launch {
            log("测试快速匹配...")
            // 实现测试逻辑
        }
    }

    private fun testGameplay() {
        CoroutineScope(Dispatchers.Main).launch {
            log("测试游戏进行...")
            // 实现测试逻辑
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        testRunner.stop()
    }
}
