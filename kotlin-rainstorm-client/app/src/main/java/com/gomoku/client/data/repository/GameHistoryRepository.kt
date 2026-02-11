package com.gomoku.client.data.repository

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.gomoku.client.domain.model.GameHistoryItem
import com.gomoku.client.domain.model.GameOutcome
import com.gomoku.client.domain.model.GameRoom
import com.gomoku.client.domain.model.Stone
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

private val Context.historyDataStore: DataStore<Preferences> by preferencesDataStore(name = "game_history")

private const val TAG = "GameHistoryRepository"

@Singleton
class GameHistoryRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val json = Json { ignoreUnknownKeys = true }

    companion object {
        private val HISTORY_KEY = stringPreferencesKey("game_history_list")
        private const val MAX_HISTORY_SIZE = 100
    }

    val gameHistory: StateFlow<List<GameHistoryItem>> = context.historyDataStore.data.map { preferences ->
        val historyJson = preferences[HISTORY_KEY] ?: "[]"
        Log.d(TAG, "Reading history from DataStore: $historyJson")
        try {
            val result = json.decodeFromString<List<GameHistoryItemDto>>(historyJson).map { dto ->
                val domain = dto.toDomain()
                Log.d(TAG, "Parsed history item: id=${domain.id}, boardSize=${domain.boardSize}, boardState.size=${domain.boardState.size}")
                domain
            }
            Log.d(TAG, "Parsed ${result.size} history items")
            result
        } catch (e: Exception) {
            Log.e(TAG, "Error parsing history: ${e.message}")
            emptyList()
        }
    }.stateIn(
        scope = CoroutineScope(Dispatchers.IO),
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = emptyList()
    )

    suspend fun addGameResult(
        gameRoom: GameRoom,
        outcome: GameOutcome,
        eloChange: Int?,
        gameMode: com.gomoku.client.domain.model.GameMode
    ) {
        Log.d(TAG, "addGameResult called: gameMode=$gameMode, outcome=$outcome")

        val boardState = gameRoom.board.cells.flatten().map { stone ->
            when (stone) {
                Stone.BLACK -> 1
                Stone.WHITE -> 2
                else -> 0
            }
        }
        Log.d(TAG, "Saving boardState: size=${boardState.size}, boardState=$boardState")

        val winningLineCoordinates = gameRoom.winningLine?.map { point ->
            Pair(point.x, point.y)
        } ?: emptyList()

        val historyItem = GameHistoryItemDto(
            id = "${gameRoom.id}_${System.currentTimeMillis()}",
            timestamp = System.currentTimeMillis(),
            gameMode = gameMode.name,
            variant = gameRoom.rules.variant.name,
            myColor = gameRoom.myColor.name,
            opponentId = gameRoom.opponentId,
            opponentName = gameRoom.opponentRankName,
            outcome = outcome.name.lowercase(),
            moveCount = gameRoom.moveNumber,
            myElo = gameRoom.finalEloChanges?.first ?: 1000,
            opponentElo = gameRoom.opponentElo,
            eloChange = eloChange,
            boardSize = gameRoom.board.size,
            boardState = boardState,
            winningLine = winningLineCoordinates
        )

        Log.d(TAG, "Saving history item: $historyItem")

        context.historyDataStore.edit { preferences ->
            val currentJson = preferences[HISTORY_KEY] ?: "[]"
            Log.d(TAG, "Current history JSON: $currentJson")
            val currentList = try {
                json.decodeFromString<List<GameHistoryItemDto>>(currentJson).toMutableList()
            } catch (e: Exception) {
                Log.e(TAG, "Error decoding history: ${e.message}")
                mutableListOf()
            }

            currentList.add(0, historyItem)

            while (currentList.size > MAX_HISTORY_SIZE) {
                currentList.removeAt(currentList.lastIndex)
            }

            val newJson = json.encodeToString(currentList)
            preferences[HISTORY_KEY] = newJson
            Log.d(TAG, "Saved new history JSON: $newJson")
        }
    }

    suspend fun clearHistory() {
        Log.d(TAG, "clearHistory called")
        context.historyDataStore.edit { preferences ->
            preferences[HISTORY_KEY] = "[]"
        }
    }

    suspend fun addLocalGameResult(
        outcome: GameOutcome,
        moveCount: Int,
        boardState: List<Int>,
        winningLine: List<Pair<Int, Int>>?,
        gameMode: com.gomoku.client.domain.model.GameMode,
        opponentName: String,
        opponentElo: Int? = null
    ) {
        Log.d(TAG, "addLocalGameResult called: gameMode=$gameMode, outcome=$outcome, moveCount=$moveCount")
        Log.d(TAG, "addLocalGameResult boardState: size=${boardState.size}, nonZero=${boardState.count { it != 0 }}")
        Log.d(TAG, "addLocalGameResult winningLine: $winningLine")

        val historyItem = GameHistoryItemDto(
            id = "local_${System.currentTimeMillis()}",
            timestamp = System.currentTimeMillis(),
            gameMode = gameMode.name,
            variant = "Freestyle",
            myColor = Stone.EMPTY.name,
            opponentId = null,
            opponentName = opponentName,
            outcome = outcome.name.lowercase(),
            moveCount = moveCount,
            myElo = 1000,
            opponentElo = opponentElo,
            eloChange = null,
            boardSize = 15,
            boardState = boardState,
            winningLine = winningLine ?: emptyList()
        )

        Log.d(TAG, "Saving local history item: $historyItem")

        context.historyDataStore.edit { preferences ->
            val currentJson = preferences[HISTORY_KEY] ?: "[]"
            Log.d(TAG, "Current history JSON: $currentJson")
            val currentList = try {
                json.decodeFromString<List<GameHistoryItemDto>>(currentJson).toMutableList()
            } catch (e: Exception) {
                Log.e(TAG, "Error decoding history: ${e.message}")
                mutableListOf()
            }

            currentList.add(0, historyItem)

            while (currentList.size > MAX_HISTORY_SIZE) {
                currentList.removeAt(currentList.lastIndex)
            }

            val newJson = json.encodeToString(currentList)
            preferences[HISTORY_KEY] = newJson
            Log.d(TAG, "Saved new local history JSON: $newJson")
        }
    }

    suspend fun deleteItem(id: String) {
        Log.d(TAG, "deleteItem called: id=$id")
        context.historyDataStore.edit { preferences ->
            val currentJson = preferences[HISTORY_KEY] ?: "[]"
            val currentList = try {
                json.decodeFromString<List<GameHistoryItemDto>>(currentJson).toMutableList()
            } catch (e: Exception) {
                mutableListOf()
            }

            currentList.removeAll { it.id == id }
            preferences[HISTORY_KEY] = json.encodeToString(currentList)
        }
    }

    @kotlinx.serialization.Serializable
    private data class GameHistoryItemDto(
        val id: String,
        val timestamp: Long,
        val gameMode: String,
        val variant: String,
        val myColor: String,
        val opponentId: String?,
        val opponentName: String = "Unknown",
        val outcome: String,
        val moveCount: Int,
        val myElo: Int,
        val opponentElo: Int?,
        val eloChange: Int?,
        val boardSize: Int = 15,
        val boardState: List<Int> = emptyList(),
        val winningLine: List<Pair<Int, Int>> = emptyList()
    ) {
        fun toDomain() = GameHistoryItem(
            id = id,
            timestamp = timestamp,
            gameMode = gameMode,
            variant = variant,
            myColor = myColor,
            opponentId = opponentId,
            opponentName = opponentName,
            outcome = outcome,
            moveCount = moveCount,
            myElo = myElo,
            opponentElo = opponentElo,
            eloChange = eloChange,
            boardSize = boardSize,
            boardState = boardState,
            winningLine = winningLine
        )
    }
}
