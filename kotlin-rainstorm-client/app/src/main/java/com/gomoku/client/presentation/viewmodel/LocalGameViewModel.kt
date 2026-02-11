package com.gomoku.client.presentation.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gomoku.client.ai.GomokuAI
import com.gomoku.client.data.preferences.PreferencesManager
import com.gomoku.client.data.repository.GameHistoryRepository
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
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import javax.inject.Inject

private const val TAG = "LocalGameViewModel"

/**
 * 本地游戏 ViewModel
 */
@HiltViewModel
class LocalGameViewModel @Inject constructor(
    private val ai: GomokuAI,
    private val preferencesManager: PreferencesManager,
    private val historyRepository: GameHistoryRepository
) : ViewModel() {

    private val _gameState = MutableStateFlow(LocalGameState())
    val gameState: StateFlow<LocalGameState> = _gameState.asStateFlow()

    private val _uiState = MutableStateFlow(LocalGameUiState.initial())
    val uiState: StateFlow<LocalGameUiState> = _uiState.asStateFlow()

    private val _appTheme = MutableStateFlow(AppTheme.CLASSIC)
    val appTheme: StateFlow<AppTheme> = _appTheme.asStateFlow()

    private val _uiEvents = MutableSharedFlow<LocalGameUiEvent>()
    val uiEvents: SharedFlow<LocalGameUiEvent> = _uiEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            _appTheme.value = preferencesManager.appTheme.first()
        }
    }

    fun setPlayerColor(color: Stone) {
        _uiState.value = _uiState.value.copy(selectedColor = color)
    }

    fun setAiDifficulty(difficulty: AIDifficulty) {
        _uiState.value = _uiState.value.copy(aiDifficulty = difficulty)
    }

    fun setGameMode(mode: GameMode) {
        _uiState.value = _uiState.value.copy(gameMode = mode)
    }

    fun startNewGame() {
        _gameState.value = LocalGameState()
        _uiState.value = LocalGameUiState.initial().copy(
            selectedColor = _uiState.value.selectedColor,
            aiDifficulty = _uiState.value.aiDifficulty,
            gameMode = _uiState.value.gameMode
        )

        // Only trigger AI move if in AI mode and player chose WHITE
        if (_uiState.value.gameMode == GameMode.LOCAL_AI && _uiState.value.selectedColor == Stone.WHITE) {
            _uiState.value = _uiState.value.copy(isAiTurn = true)
            viewModelScope.launch {
                delay(500)
                makeAiMove()
            }
        }
    }

    fun placeStone(point: Point) {
        val currentState = _gameState.value

        if (!currentState.board.isValidMove(point)) {
            viewModelScope.launch {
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

        // Determine if AI should move next
        val shouldAiMove = _uiState.value.gameMode == GameMode.LOCAL_AI &&
                          newState.currentPlayer != _uiState.value.selectedColor

        _uiState.value = _uiState.value.copy(
            moveHistory = _uiState.value.moveHistory + moveRecord,
            currentPlayer = newState.currentPlayer,
            isAiTurn = shouldAiMove,
            showConfirmationDialog = false,
            pendingConfirmationPoint = null
        )

        newState.gameResult?.let { result ->
            _uiState.value = _uiState.value.copy(
                isGameOver = true,
                gameResult = result
            )
            viewModelScope.launch {
                val winner = when (result) {
                    LocalGameResult.BLACK_WIN -> Stone.BLACK
                    LocalGameResult.WHITE_WIN -> Stone.WHITE
                    LocalGameResult.DRAW -> Stone.EMPTY
                }
                _uiEvents.emit(LocalGameUiEvent.GameOver(winner))

                // 保存本地游戏到历史记录
                saveLocalGameToHistory(result, newState)
            }
        }

        if (_uiState.value.isAiTurn && !newState.isGameOver && _uiState.value.gameMode == GameMode.LOCAL_AI) {
            viewModelScope.launch {
                delay(500)
                makeAiMove()
            }
        }
    }

    fun undo() {
        val history = _uiState.value.moveHistory
        if (history.isEmpty()) return

        val newHistory = history.dropLast(1)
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

    fun setPreviewPoint(point: Point?) {
        _uiState.value = _uiState.value.copy(previewPoint = point)
    }

    fun getMoveHistory(): List<LocalMoveRecord> = _uiState.value.moveHistory

    /**
     * Clear the current game and reset to initial state
     */
    fun clearGame() {
        _gameState.value = LocalGameState()
        _uiState.value = LocalGameUiState.initial()
    }

    private fun makeAiMove() {
        val board = _gameState.value.board
        val aiColor = _uiState.value.selectedColor.opposite()
        val aiMove = ai.findBestMove(board, aiColor)
        if (aiMove != null) {
            placeStone(aiMove)
        }
    }

    private fun saveLocalGameToHistory(result: LocalGameResult, state: LocalGameState) {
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

        val winningLineCoordinates = state.winningLine?.map { point ->
            Pair(point.x, point.y)
        }

        Log.d(TAG, "Saving local game: outcome=$outcome, moveCount=${state.moveHistory.size}, opponent=$opponentName")

        viewModelScope.launch {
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

    override fun onCleared() {
        super.onCleared()
    }
}

sealed class LocalGameUiEvent {
    object InvalidMove : LocalGameUiEvent()
    data class GameOver(val winner: Stone) : LocalGameUiEvent()
}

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
