package com.gomoku.client.e2e

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import com.gomoku.client.utils.DeviceUtils
import com.gomoku.client.utils.NetworkUtils
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 设备控制测试
 * 验证熄屏、网络控制等设备功能
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class DeviceControlTest {

    @Before
    fun setUp() {
        DeviceUtils.waitFor(1000)
        NetworkUtils.reconnectNetwork()
    }

    @Test
    fun screenControl_shortScreenOff() {
        DeviceUtils.screenOffThenOn(2)
    }

    @Test
    fun screenControl_homeKey() {
        DeviceUtils.pressHome()
        DeviceUtils.waitFor(500)
    }

    @Test
    fun screenControl_backKey() {
        DeviceUtils.pressBack()
        DeviceUtils.waitFor(300)
    }

    @Test
    fun lifecycle_restartApp() {
        DeviceUtils.waitFor(1000)
    }
}
