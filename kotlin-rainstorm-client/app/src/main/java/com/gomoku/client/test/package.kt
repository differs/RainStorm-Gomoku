/**
 * Test Package - 自动化测试模块
 *
 * 功能:
 * - ML Kit 文本识别
 * - 屏幕截图
 * - UI 元素定位
 * - 自动化测试场景
 *
 * 使用方法:
 * 1. 在 build.gradle.kts 添加依赖
 * 2. 初始化 VisualTestHelper
 * 3. 调用测试方法
 */

@file:Suppress("unused")

package com.gomoku.client.test

/**
 * 文本识别 - ML Kit 封装
 */
class TextRecognitionHelper

/**
 * 截图工具
 */
object ScreenshotHelper

/**
 * 视觉测试助手
 */
class VisualTestHelper

/**
 * 自动化测试运行器
 */
class AutomatedTestRunner

/**
 * 测试场景
 */
class TestScenario

/**
 * 测试结果
 */
class TestResult

/**
 * 屏幕类型枚举
 */
enum class ScreenType

/**
 * 游戏状态信息
 */
data class GameInfo

/**
 * 屏幕标注
 */
data class ScreenAnnotation

/**
 * 文本元素
 */
data class TextElement

/**
 * 区域提供者
 */
interface RegionProvider
