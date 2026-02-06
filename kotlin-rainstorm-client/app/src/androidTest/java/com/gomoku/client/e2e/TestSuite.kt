package com.gomoku.client.e2e

/**
 * 测试套件汇总
 *
 * 本测试套件包含以下测试类别：
 *
 * 1. NavigationTest - 页面导航测试
 *    - TC001: 启动应用进入主菜单
 *    - TC002: 主菜单→本地游戏→返回主菜单
 *    - TC003: 主菜单→在线游戏→取消匹配→返回主菜单
 *    - TC004: 主菜单→AI对战→选择难度
 *    - TC005: 主菜单→账户设置→隐私政策→返回
 *    - TC006: 主菜单→账户设置→关于→返回
 *    - TC007: 完整导航链测试
 *    - TC008: 页面返回验证
 *
 * 2. GamePlayTest - 游戏交互测试
 *    - TC201: 本地游戏-新游戏开始
 *    - TC202: 本地游戏-黑白轮流落子
 *    - TC203: 本地游戏-连续落子验证
 *    - TC204: 本地游戏-撤销功能
 *    - TC205: 本地游戏-重新开始
 *    - TC206~TC208: AI游戏测试
 *    - TC209: 完整游戏流程
 *    - TC210~TC211: 边界测试
 *
 * 3. StateRecoveryTest - 状态恢复测试
 *    - TC101~TC104: 熄屏恢复测试
 *    - TC201~TC203: 网络中断恢复测试
 *    - TC301~TC305: 应用生命周期测试
 *
 * 运行方式：
 * ./gradlew connectedAndroidTest
 *
 * 或运行特定测试：
 * ./gradlew connectedAndroidTest --tests "com.gomoku.client.e2e.NavigationTest"
 */
object TestSuite {
    const val PACKAGE = "com.gomoku.client.e2e"
}
