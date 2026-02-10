package com.gomoku.client.presentation.model

import com.gomoku.client.domain.model.Point
import com.gomoku.client.domain.model.Stone
import com.gomoku.client.domain.model.LocalGameResult as DomainLocalGameResult

/**
 * UI状态模型：游戏界面渲染状态
 *
 * 包含仅与UI渲染相关的数据，与领域逻辑完全分离。
 */
data class GameUiState(
    val moveNumbers: Map<Point, Int> = emptyMap(),
    val lastMovesHistory: List<Point> = emptyList(),
    val winningLine: List<Point>? = null,
    val lastMove: Point? = null,
    val isWaitingForServer: Boolean = false,
    val previewPoint: Point? = null,
    val showConfirmationDialog: Boolean = false,
    val pendingConfirmationPoint: Point? = null,
    val isPaused: Boolean = false,
    val showUndoDialog: Boolean = false,
    val showPauseMenu: Boolean = false
) {
    val lastMoveNumber: Int?
        get() = lastMove?.let { moveNumbers[it] }

    fun isLastMove(point: Point): Boolean = lastMove == point

    fun isRecentMove(point: Point): Boolean = point in lastMovesHistory.takeLast(2)

    val highlightedPoints: List<Point>
        get() = lastMovesHistory.takeLast(2)

    fun withNewMove(point: Point, moveNumber: Int): GameUiState {
        val newMoveNumbers = moveNumbers + (point to moveNumber)
        val newHistory = (lastMovesHistory + point).takeLast(2)
        return copy(
            moveNumbers = newMoveNumbers,
            lastMovesHistory = newHistory,
            lastMove = point,
            previewPoint = null,
            showConfirmationDialog = false,
            pendingConfirmationPoint = null
        )
    }

    fun withWinningLine(line: List<Point>): GameUiState = copy(winningLine = line)

    fun withPreview(point: Point?): GameUiState = copy(previewPoint = point)

    fun withPaused(paused: Boolean): GameUiState = copy(isPaused = paused, showPauseMenu = paused)

    companion object {
        fun initial(): GameUiState = GameUiState()
    }
}

/**
 * 本地游戏UI状态
 */
data class LocalGameUiState(
    val moveHistory: List<LocalMoveRecord> = emptyList(),
    val currentPlayer: Stone = Stone.BLACK,
    val selectedColor: Stone = Stone.BLACK,
    val aiDifficulty: com.gomoku.client.domain.model.AIDifficulty = com.gomoku.client.domain.model.AIDifficulty.MEDIUM,
    val isAiTurn: Boolean = false,
    val isGameOver: Boolean = false,
    val gameResult: DomainLocalGameResult? = null,
    val showConfirmationDialog: Boolean = false,
    val pendingConfirmationPoint: Point? = null,
    val previewPoint: Point? = null,
    val gameMode: com.gomoku.client.domain.model.GameMode = com.gomoku.client.domain.model.GameMode.LOCAL_AI
) {
    val moveCount: Int get() = moveHistory.size

    fun withUndo(): LocalGameUiState {
        if (moveHistory.isEmpty() || isGameOver) return this
        val newHistory = moveHistory.dropLast(1)
        val newPlayer = if (moveHistory.isNotEmpty()) {
            moveHistory.last().player.opposite()
        } else {
            Stone.BLACK
        }
        return copy(
            moveHistory = newHistory,
            currentPlayer = newPlayer,
            isGameOver = false,
            gameResult = null
        )
    }

    fun withGameOver(result: DomainLocalGameResult): LocalGameUiState {
        return copy(isGameOver = true, gameResult = result, isAiTurn = false)
    }

    companion object {
        fun initial(): LocalGameUiState = LocalGameUiState()
    }
}

/**
 * 本地游戏落子记录
 */
data class LocalMoveRecord(
    val point: Point,
    val player: Stone,
    val moveNumber: Int,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Stone扩展函数：获取对手颜色
 */
private fun Stone.opposite(): Stone {
    return when (this) {
        Stone.BLACK -> Stone.WHITE
        Stone.WHITE -> Stone.BLACK
        else -> Stone.EMPTY
    }
}
