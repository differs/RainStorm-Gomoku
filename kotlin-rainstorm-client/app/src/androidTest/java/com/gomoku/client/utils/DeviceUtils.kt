package com.gomoku.client.utils

import java.io.IOException

/**
 * 设备控制工具类
 * 使用ADB命令实现设备控制
 */
object DeviceUtils {

    private const val EMULATOR_NAME = "RainstormEmulator"

    /**
     * 等待指定时间
     */
    fun waitFor(millis: Long) {
        Thread.sleep(millis)
    }

    /**
     * 模拟按下电源键（熄屏/亮屏）
     */
    fun pressPowerKey() {
        exec("adb shell input keyevent POWER")
    }

    /**
     * 熄屏并等待指定时间
     */
    fun screenOff(seconds: Int = 5) {
        pressPowerKey()
        waitFor(100)
        Thread.sleep(seconds * 1000L)
    }

    /**
     * 亮屏
     */
    fun screenOn() {
        pressPowerKey()
        waitFor(100)
    }

    /**
     * 熄屏指定时间后自动亮屏
     */
    fun screenOffThenOn(seconds: Int = 5) {
        screenOff(seconds)
        screenOn()
    }

    /**
     * 按下返回键
     */
    fun pressBack() {
        exec("adb shell input keyevent BACK")
    }

    /**
     * 按下Home键
     */
    fun pressHome() {
        exec("adb shell input keyevent HOME")
    }

    /**
     * 获取当前设备方向
     */
    fun getRotation(): Int {
        return try {
            val output = exec("adb shell dumpsys display | grep mRotation")
            output.toIntOrNull() ?: 0
        } catch (e: Exception) {
            0
        }
    }

    /**
     * 获取屏幕宽度
     */
    fun getScreenWidth(): Int {
        return try {
            val output = exec("adb shell wm size | grep 'Physical size'")
            val size = output.split(" ")[2]
            size.split("x")[0].toInt()
        } catch (e: Exception) {
            1080
        }
    }

    /**
     * 获取屏幕高度
     */
    fun getScreenHeight(): Int {
        return try {
            val output = exec("adb shell wm size | grep 'Physical size'")
            val size = output.split(" ")[2]
            size.split("x")[1].toInt()
        } catch (e: Exception) {
            1920
        }
    }

    /**
     * 获取设备状态
     */
    fun getDeviceStatus(): String {
        return try {
            exec("adb get-state")
        } catch (e: Exception) {
            "unknown"
        }
    }

    /**
     * 执行ADB命令
     */
    private fun exec(command: String): String {
        return try {
            val process = Runtime.getRuntime().exec(command)
            process.waitFor()
            process.inputStream.bufferedReader().readText().trim()
        } catch (e: IOException) {
            ""
        } catch (e: InterruptedException) {
            ""
        }
    }
}

/**
 * App生命周期控制
 */
object AppLifecycleUtils {

    private const val PACKAGE_NAME = "org.wedevs.gomokurainstorm"

    /**
     * 启动应用
     */
    fun launchApp() {
        exec("adb shell am start -n $PACKAGE_NAME/$PACKAGE_NAME.presentation.ui.MainActivity")
        DeviceUtils.waitFor(1000)
    }

    /**
     * 关闭应用（强制停止）
     */
    fun closeApp() {
        exec("adb shell am force-stop $PACKAGE_NAME")
        DeviceUtils.waitFor(500)
    }

    /**
     * 重启应用
     */
    fun restartApp() {
        closeApp()
        DeviceUtils.waitFor(1000)
        launchApp()
    }

    /**
     * 进入后台
     */
    fun goToBackground() {
        DeviceUtils.pressHome()
        DeviceUtils.waitFor(500)
    }

    /**
     * 返回前台
     */
    fun bringToForeground() {
        launchApp()
    }

    /**
     * 清除应用数据
     */
    fun clearAppData() {
        exec("adb shell pm clear $PACKAGE_NAME")
        DeviceUtils.waitFor(1000)
    }

    /**
     * 重启应用（冷启动）
     */
    fun coldRestart() {
        closeApp()
        DeviceUtils.waitFor(2000)
        launchApp()
    }

    /**
     * 执行ADB命令
     */
    private fun exec(command: String): String {
        return try {
            val process = Runtime.getRuntime().exec(command)
            process.waitFor()
            process.inputStream.bufferedReader().readText().trim()
        } catch (e: IOException) {
            ""
        } catch (e: InterruptedException) {
            ""
        }
    }
}
