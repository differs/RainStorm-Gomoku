package com.gomoku.client.presentation.viewmodel

/**
 * @deprecated GameViewModel 已被废弃。
 *
 * 请使用专用的 ViewModel：
 * - [OnlineGameViewModel] - 在线游戏
 * - [LocalGameViewModel] - 本地游戏
 * - [SpectatorViewModel] - 观战模式
 * - [SettingsViewModel] - 用户设置
 *
 * 此类保留仅用于向后兼容，将在后续版本中移除。
 */
@Deprecated(
    message = "Use OnlineGameViewModel, LocalGameViewModel, SpectatorViewModel, or SettingsViewModel instead",
    replaceWith = ReplaceWith("OnlineGameViewModel"),
    level = DeprecationLevel.WARNING
)
abstract class GameViewModel {
    // 此抽象类已废弃，不应被直接实例化
    // 所有功能已迁移到专用 ViewModel
}
