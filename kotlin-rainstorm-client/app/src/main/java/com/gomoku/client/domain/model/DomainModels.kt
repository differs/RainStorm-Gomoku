package com.gomoku.client.domain.model

data class Player(
    val id: String,
    val publicKey: String,
    val nickname: String? = null,
    val elo: Int = 1000,
    val wins: Int = 0,
    val losses: Int = 0,
    val draws: Int = 0,
    val streak: Int = 0,
    val maxStreak: Int = 0,
    val rank: Int = 0,
    val rankName: String = "Beginner",
    val country: String? = null
) {
    val totalGames: Int get() = wins + losses + draws
    val winRate: Float get() = if (totalGames > 0) wins.toFloat() / totalGames else 0f
}

data class GameRoom(
    val id: String,
    val playerBlack: String,
    val playerWhite: String,
    val board: Board,
    val nextPlayer: Stone,
    val moveNumber: Int,
    val lastMove: Point?,
    val rules: GameRules,
    val myColor: Stone,
    val opponentId: String,
    val opponentElo: Int,
    val opponentRankName: String,
    val opponentCountry: String?,
    val opponentCountryCode: String? = null,
    val isOpponentDisconnected: Boolean = false,
    val disconnectedRemainingSeconds: Long? = null,
    val outcome: GameOutcome? = null,
    val finalEloChanges: Pair<Int, Int>? = null,
    val eloChange: Int? = null,
    val adBonusUsed: Boolean = false,
    val adBonusMultiplier: Double = 1.0,
    val adBonus: Int? = null,
    val moveNumbers: Map<Point, Int> = emptyMap(),
    val lastMovesHistory: List<Point> = emptyList(),
    val winningLine: List<Point>? = null
) {
    val isMyTurn: Boolean get() = nextPlayer == myColor
    val isGameOver: Boolean get() = outcome != null
    val opponentColor: Stone get() = if (myColor == Stone.BLACK) Stone.WHITE else Stone.BLACK
}

data class Board(
    val size: Int = 15,
    val cells: List<List<Stone>> = List(size) { List(size) { Stone.EMPTY } }
) {
    fun placeStone(point: Point, stone: Stone): Board {
        return if (point.x in 0 until size && point.y in 0 until size && cells[point.y][point.x] == Stone.EMPTY) {
            copy(cells = cells.mapIndexed { y, row ->
                row.mapIndexed { x, cell ->
                    if (x == point.x && y == point.y) stone else cell
                }
            })
        } else {
            this
        }
    }

    fun getStone(point: Point): Stone {
        return if (point.x in 0 until size && point.y in 0 until size) {
            cells[point.y][point.x]
        } else {
            Stone.EMPTY
        }
    }

    fun isValidMove(point: Point): Boolean {
        return point.x in 0 until size && point.y in 0 until size &&
               cells[point.y][point.x] == Stone.EMPTY
    }

    fun toFlatList(): List<Int> {
        return cells.flatten().map { it.toInt() }
    }

    companion object {
        fun fromFlatList(list: List<Int>, size: Int = 15): Board {
            val cells = list.chunked(size).map { chunk ->
                chunk.map { value ->
                    Stone.fromInt(value)
                }
            }
            return Board(size = size, cells = cells)
        }
    }
}

enum class Stone {
    EMPTY,
    BLACK,
    WHITE;

    fun toInt(): Int = when (this) {
        EMPTY -> 0
        BLACK -> 1
        WHITE -> 2
    }

    companion object {
        fun fromInt(value: Int): Stone = when (value) {
            1 -> BLACK
            2 -> WHITE
            else -> EMPTY
        }

        fun fromString(value: String): Stone = when (value.lowercase()) {
            "black" -> BLACK
            "white" -> WHITE
            else -> EMPTY
        }
    }
}

data class Point(
    val x: Int,
    val y: Int
) {
    fun toDto() = com.gomoku.client.data.dto.Point(x, y)
}

data class GameRules(
    val boardSize: Int = 15,
    val variant: GameVariant = GameVariant.FREESTYLE,
    val timeoutSeconds: Long = 300,
    val forfeitPenalty: Int = -20
)

enum class GameVariant {
    FREESTYLE,
    RENJU;

    companion object {
        fun fromString(value: String): GameVariant {
            return when (value.lowercase()) {
                "renju" -> RENJU
                else -> FREESTYLE
            }
        }
    }

    fun toServerString(): String {
        return when (this) {
            FREESTYLE -> "freestyle"
            RENJU -> "renju"
        }
    }
}

enum class GameOutcome {
    WIN,
    LOSE,
    DRAW,
    RESIGN,
    TIMEOUT,
    FORFEIT
}

enum class GameStatus {
    IDLE,
    MATCHMAKING,
    IN_PROGRESS,
    GAME_OVER,
    RECONNECTING
}

data class RankInfo(
    val rank: Int,
    val name: String,
    val minElo: Int,
    val maxElo: Int
)

data class MatchmakingState(
    val status: MatchmakingStatus = MatchmakingStatus.IDLE,
    val waitTimeSeconds: Int = 0,
    val estimatedWait: Int = 0
)

enum class MatchmakingStatus {
    IDLE,
    SEARCHING,
    FOUND,
    CANCELLED
}

data class ConnectionState(
    val status: ConnectionStatus = ConnectionStatus.DISCONNECTED,
    val lastError: String? = null,
    val reconnectingInSeconds: Int? = null,
    val serverUrl: String = ""
)

enum class ConnectionStatus {
    /// WebSocket connected AND handshake complete, player_id is valid
    READY,
    /// WebSocket TCP connection established, waiting for handshake
    CONNECTED,
    /// Currently connecting
    CONNECTING,
    /// Disconnected
    DISCONNECTED,
    /// Reconnecting
    RECONNECTING,
    /// Connection error
    ERROR
}
