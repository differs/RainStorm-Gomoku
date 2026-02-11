package com.gomoku.client.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gomoku.client.data.preferences.PreferencesManager
import com.gomoku.client.data.repository.LocalGameStateRepository
import com.gomoku.client.domain.model.AIDifficulty
import com.gomoku.client.domain.model.GameMode
import com.gomoku.client.domain.model.LocalGameState
import com.gomoku.client.domain.model.Point
import com.gomoku.client.domain.model.Stone
import com.gomoku.client.presentation.model.LocalGameUiState
import com.gomoku.client.presentation.model.LocalMoveRecord
import com.gomoku.client.presentation.ui.theme.AppTheme
import com.gomoku.client.presentation.viewmodel.events.LocalGameUiEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * 本地游戏 ViewModel
 *
 * 职责：
 * - 作为 UI 层与 Repository 之间的桥梁
 * - 暴露 Repository 中的状态给 UI
 * - 委托所有业务逻辑给 LocalGameStateRepository
 *
 * 状态管理委托给 LocalGameStateRepository
 */
@HiltViewModel
class LocalGameViewModel @Inject constructor(
    private val preferencesManager: PreferencesManager,
    private val stateRepository: LocalGameStateRepository
) : ViewModel() {

    // ========== 暴露 Repository 的状态 ==========

    val gameState: StateFlow<LocalGameState> = stateRepository.gameState
    val uiState: StateFlow<LocalGameUiState> = stateRepository.uiState
    val appTheme: StateFlow<AppTheme> = stateRepository.appTheme
    val uiEvents: SharedFlow<LocalGameUiEvent> = stateRepository.uiEvents

    init {
        // 加载用户主题偏好
        viewModelScope.launch {
            val theme = preferencesManager.appTheme.first()
            // 主题已在 Repository 中管理
        }
    }

    // ========== 委托方法 ==========

    fun setPlayerColor(color: Stone) {
        stateRepository.setPlayerColor(color)
    }

    fun setAiDifficulty(difficulty: AIDifficulty) {
        stateRepository.setAiDifficulty(difficulty)
    }

    fun setGameMode(mode: GameMode) {
        stateRepository.setGameMode(mode)
    }

    fun startNewGame() {
        stateRepository.startNewGame()
    }

    fun placeStone(point: Point) {
        stateRepository.placeStone(point)
    }

    fun undo() {
        stateRepository.undo()
    }

    fun clearGame() {
        stateRepository.clearGame()
    }

    fun setPreviewPoint(point: Point?) {
        stateRepository.setPreviewPoint(point)
    }

    fun showConfirmation(point: Point) {
        stateRepository.showConfirmation(point)
    }

    fun hideConfirmation() {
        stateRepository.hideConfirmation()
    }

    fun getMoveHistory(): List<LocalMoveRecord> = stateRepository.uiState.value.moveHistory
}
