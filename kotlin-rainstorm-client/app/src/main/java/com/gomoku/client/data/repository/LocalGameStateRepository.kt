package com.gomoku.client.data.repository

import android.util.Log
import androidx.lifecycle.viewModelScope
import com.gomoku.client.ai.GomokuAI
import com.gomoku.client.domain.model.AIDifficulty
import com.gomoku.client.domain.model.Board
import com.gomoku.client.domain.model.GameMode
import com.gomoku.client.domain.model.GameOutcome
import com.gomoku.client.domain.model.LocalGameResult
import com.gomoku.client.domain.model.LocalGameState
import com.gomoku.client.domain.model.MoveRecord
import com.gomoku.client.domain.model.Point
import com.gomoku.client.domain.model.Stone
import com.gomoku.client.presentation.model.LocalGameUiState
import com.gomoku.client.presentation.model.LocalMoveRecord
import com.gomoku.client.presentation.ui.theme.AppTheme
import com.gomoku.client.presentation.viewmodel.events.LocalGameUiEvent
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

private const val TAG = "LocalGameStateRepo"

/**
 * 本地游戏状态 Repository
 *
 * 职责：
 * - 统一管理本地游戏的所有状态
 * - 提供状态读写方法
 * - 处理游戏逻辑
 * - 保存游戏历史
 *
 * 遵循与 OnlineGameStateRepository 相同的架构模式
 */
@Singleton
class LocalGameStateRepository @Inject constructor(
    private val ai: GomokuAI,
    private val historyRepository: GameHistoryRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // ========== 核心状态 ==========

    private val _gameState = MutableStateFlow(LocalGameState())
    val gameState: StateFlow<LocalGameState> = _gameState.asStateFlow()

    private val _uiState = MutableStateFlow(LocalGameUiState.initial())
    val uiState: StateFlow<LocalGameUiState> = _uiState.asStateFlow()

    private val _appTheme = MutableStateFlow(AppTheme.CLASSIC)
    val appTheme: StateFlow<AppTheme> = _appTheme.asStateFlow()

    private val _uiEvents = MutableSharedFlow<LocalGameUiEvent>()
    val uiEvents: SharedFlow<LocalGameUiEvent> = _uiEvents.asSharedFlow()

    // ========== 状态设置方法 ==========

    fun setPlayerColor(color: Stone) {
        _uiState.value = _uiState.value.copy(selectedColor = color)
    }

    fun setAiDifficulty(difficulty: AIDifficulty) {
        _uiState.value = _uiState.value.copy(aiDifficulty = difficulty)
    }

    fun setGameMode(mode: GameMode) {
        _uiState.value = _uiState.value.copy(gameMode = mode)
    }

    // ========== 游戏生命周期 ==========

    fun startNewGame() {
        Log.d(TAG, "startNewGame: mode=${_uiState.value.gameMode}")
        _gameState.value = LocalGameState()
        _uiState.value = LocalGameUiState.initial().copy(
            selectedColor = _uiState.value.selectedColor,
            aiDifficulty = _uiState.value.aiDifficulty,
            gameMode = _uiState.value.gameMode
        )

        // 如果是 AI 模式且玩家选白棋，AI 先手
        if (_uiState.value.gameMode == GameMode.LOCAL_AI &&
            _uiState.value.selectedColor == Stone.WHITE) {
            _uiState.value = _uiState.value.copy(isAiTurn = true)
            scope.launch {
                kotlinx.coroutines.delay(500)
                makeAiMove()
            }
        }
    }

    fun placeStone(point: Point) {
        val currentState = _gameState.value

        if (!currentState.board.isValidMove(point)) {
            scope.launch {
                _uiEvents.emit(LocalGameUiEvent.InvalidMove)
            }
            return
        }

        val newState = currentState.placeStone(point)
        _gameState.value = newState

        val moveRecord = LocalMoveRecord(
            point = point,
            player = currentState.currentPlayer,
            moveNumber = currentState.moveHistory.size + 1
        )

        // 判断 AI 是否应该下一步
        val shouldAiMove = _uiState.value.gameMode == GameMode.LOCAL_AI &&
                          newState.currentPlayer != _uiState.value.selectedColor

        _uiState.value = _uiState.value.copy(
            moveHistory = _uiState.value.moveHistory + moveRecord,
            currentPlayer = newState.currentPlayer,
            isAiTurn = shouldAiMove,
            showConfirmationDialog = false,
            pendingConfirmationPoint = null
        )

        // 游戏结束处理
        newState.gameResult?.let { result ->
            _uiState.value = _uiState.value.copy(
                isGameOver = true,
                gameResult = result
            )

            Log.d(TAG, "=== GAME OVER ===")
            Log.d(TAG, "result=$result")
            Log.d(TAG, "newState.board.size=${newState.board.size}")
            Log.d(TAG, "newState.moveHistory.size=${newState.moveHistory.size}")

            // 统计非空棋子数量
            val nonEmptyCount = newState.board.cells.flatten().count { it != Stone.EMPTY }
            Log.d(TAG, "newState.board non-empty cells: $nonEmptyCount")

            scope.launch {
                val winner = when (result) {
                    LocalGameResult.BLACK_WIN -> Stone.BLACK
                    LocalGameResult.WHITE_WIN -> Stone.WHITE
                    LocalGameResult.DRAW -> Stone.EMPTY
                }
                _uiEvents.emit(LocalGameUiEvent.GameOver(winner))

                Log.d(TAG, "Calling saveLocalGameToHistory...")
                saveLocalGameToHistory(result, newState)
                Log.d(TAG, "saveLocalGameToHistory completed")
            }
        }

        // AI 下棋
        if (_uiState.value.isAiTurn && !newState.isGameOver &&
            _uiState.value.gameMode == GameMode.LOCAL_AI) {
            scope.launch {
                kotlinx.coroutines.delay(500)
                makeAiMove()
            }
        }
    }

    fun undo() {
        val history = _uiState.value.moveHistory
        if (history.isEmpty()) return

        val isAiMode = _uiState.value.gameMode == GameMode.LOCAL_AI
        
        // AI 模式：撤销 2 步（用户 + AI），让用户继续下棋
        // 双人模式：撤销 1 步
        val stepsToUndo = if (isAiMode && history.size >= 2) 2 else 1
        
        val newHistory = history.dropLast(stepsToUndo)
        var revertedBoard = Board(size = 15)
        newHistory.forEach { record ->
            revertedBoard = revertedBoard.placeStone(record.point, record.player)
        }

        val lastMovePlayer = if (history.isNotEmpty()) history.last().player else Stone.BLACK

        _gameState.value = _gameState.value.copy(
            board = revertedBoard,
            currentPlayer = lastMovePlayer.opposite(),
            moveHistory = newHistory.map { it.toDomain() },
            isGameOver = false,
            gameResult = null
        )

        _uiState.value = _uiState.value.copy(
            moveHistory = newHistory,
            currentPlayer = lastMovePlayer.opposite(),
            isAiTurn = lastMovePlayer.opposite() == _uiState.value.selectedColor.opposite(),
            isGameOver = false,
            gameResult = null
        )
    }

    fun clearGame() {
        Log.d(TAG, "clearGame")
        _gameState.value = LocalGameState()
        
        // Preserve difficulty and color settings when clearing game
        val savedDifficulty = _uiState.value.aiDifficulty
        val savedColor = _uiState.value.selectedColor
        _uiState.value = LocalGameUiState.initial().copy(
            aiDifficulty = savedDifficulty,
            selectedColor = savedColor
        )
    }

    fun setPreviewPoint(point: Point?) {
        _uiState.value = _uiState.value.copy(previewPoint = point)
    }

    fun showConfirmation(point: Point) {
        _uiState.value = _uiState.value.copy(
            showConfirmationDialog = true,
            pendingConfirmationPoint = point,
            previewPoint = point
        )
    }

    fun hideConfirmation() {
        _uiState.value = _uiState.value.copy(
            showConfirmationDialog = false,
            pendingConfirmationPoint = null,
            previewPoint = null
        )
    }

    // ========== AI 相关 ==========

    private fun makeAiMove() {
        // Race condition protection: check if it's AI's turn
        if (!_uiState.value.isAiTurn) {
            Log.d(TAG, "makeAiMove: Not AI's turn, skipping")
            return
        }

        val board = _gameState.value.board
        val aiColor = _uiState.value.selectedColor.opposite()
        val aiMove = ai.findBestMove(board, aiColor)
        if (aiMove != null) {
            placeStone(aiMove)
        }
    }

    // ========== 历史保存 ==========

    private fun saveLocalGameToHistory(result: LocalGameResult, state: LocalGameState) {
        Log.d(TAG, "saveLocalGameToHistory: state.board.size=${state.board.size}")
        Log.d(TAG, "state.board.cells[0].size=${state.board.cells.getOrNull(0)?.size}")
        Log.d(TAG, "state.board.cells.flatten().size=${state.board.cells.flatten().size}")

        val gameMode = _uiState.value.gameMode
        val opponentName = when (gameMode) {
            GameMode.LOCAL_AI -> "AI (${_uiState.value.aiDifficulty?.name?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "Medium"})"
            else -> "Player 2"
        }
        val opponentElo = when (gameMode) {
            GameMode.LOCAL_AI -> when (_uiState.value.aiDifficulty) {
                AIDifficulty.EASY -> 800
                AIDifficulty.MEDIUM -> 1200
                AIDifficulty.HARD -> 1800
                null -> 1000
            }
            else -> null
        }

        val outcome = when (result) {
            LocalGameResult.BLACK_WIN -> {
                if (_uiState.value.selectedColor == Stone.BLACK) GameOutcome.WIN else GameOutcome.LOSE
            }
            LocalGameResult.WHITE_WIN -> {
                if (_uiState.value.selectedColor == Stone.WHITE) GameOutcome.WIN else GameOutcome.LOSE
            }
            LocalGameResult.DRAW -> GameOutcome.DRAW
        }

        val boardState = state.board.cells.flatten().map { stone ->
            when (stone) {
                Stone.BLACK -> 1
                Stone.WHITE -> 2
                else -> 0
            }
        }

        Log.d(TAG, "boardState prepared: size=${boardState.size}")
        Log.d(TAG, "boardState sample (first 10): ${boardState.take(10)}")
        Log.d(TAG, "nonZero cells in boardState: ${boardState.count { it != 0 }}")

        val winningLineCoordinates = state.winningLine?.map { point ->
            Pair(point.x, point.y)
        }

        Log.d(TAG, "outcome=$outcome, moveCount=${state.moveHistory.size}")

        scope.launch {
            historyRepository.addLocalGameResult(
                outcome = outcome,
                moveCount = state.moveHistory.size,
                boardState = boardState,
                winningLine = winningLineCoordinates,
                gameMode = gameMode,
                opponentName = opponentName,
                opponentElo = opponentElo
            )
        }
    }
}

// 扩展函数
private fun LocalMoveRecord.toDomain(): MoveRecord {
    return MoveRecord(point = point, player = player, moveNumber = moveNumber)
}

private fun Stone.opposite(): Stone {
    return when (this) {
        Stone.BLACK -> Stone.WHITE
        Stone.WHITE -> Stone.BLACK
        else -> Stone.EMPTY
    }
}
