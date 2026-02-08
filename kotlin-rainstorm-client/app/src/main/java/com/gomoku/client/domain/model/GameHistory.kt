package com.gomoku.client.domain.model

import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

data class GameHistoryItem(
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
    val formattedTime: String
        get() {
            val dateTime = LocalDateTime.ofInstant(
                Instant.ofEpochMilli(timestamp),
                ZoneId.systemDefault()
            )
            return dateTime.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
        }

    val isWin: Boolean get() = outcome == "win"
    val isLose: Boolean get() = outcome == "lose"
    val isDraw: Boolean get() = outcome == "draw"

    fun getBoard(): Board {
        return Board.fromFlatList(boardState, boardSize)
    }
}

enum class GameHistoryFilter {
    ALL, WINS, LOSSES, DRAWS
}

enum class GameHistoryModeFilter {
    ALL, ONLINE, LOCAL_PVP, LOCAL_AI
}
