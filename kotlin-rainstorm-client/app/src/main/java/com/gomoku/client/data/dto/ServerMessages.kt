package com.gomoku.client.data.dto

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed class ServerMessage {
    abstract val type: String
}

@Serializable
@SerialName("handshake_ok")
data class HandshakeOk(
    @SerialName("server_public_key") val serverPublicKey: String,
    @SerialName("your_id") val yourId: String,
    @SerialName("your_elo") val yourElo: Int,
    @SerialName("your_nickname") val yourNickname: String? = null
) : ServerMessage() {
    override val type: String = "handshake_ok"
}

@Serializable
@SerialName("error")
data class ErrorMessage(
    val code: Int,
    val message: String,
    val hint: String? = null
) : ServerMessage() {
    override val type: String = "error"
}

@Serializable
@SerialName("room_created")
data class RoomCreated(
    @SerialName("room_id") val roomId: String
) : ServerMessage() {
    override val type: String = "room_created"
}

@Serializable
@SerialName("room_joined")
data class RoomJoined(
    @SerialName("room_id") val roomId: String,
    @SerialName("opponent_id") val opponentId: String,
    @SerialName("opponent_elo") val opponentElo: Int,
    @SerialName("opponent_country") val opponentCountry: String,
    val color: String
) : ServerMessage() {
    override val type: String = "room_joined"
}

@Serializable
@SerialName("match_found")
data class MatchFound(
    @SerialName("room_id") val roomId: String,
    @SerialName("player_black") val playerBlack: String,
    @SerialName("player_black_elo") val playerBlackElo: Int,
    @SerialName("player_black_country") val playerBlackCountry: String? = null,
    @SerialName("player_black_rank_name") val playerBlackRankName: String,
    @SerialName("player_white") val playerWhite: String,
    @SerialName("player_white_elo") val playerWhiteElo: Int,
    @SerialName("player_white_country") val playerWhiteCountry: String? = null,
    @SerialName("player_white_rank_name") val playerWhiteRankName: String,
    val rules: String,
    @SerialName("your_color") val yourColor: String
) : ServerMessage() {
    override val type: String = "match_found"
}

@Serializable
@SerialName("matchmaking_update")
data class MatchmakingUpdate(
    val status: String,
    @SerialName("queue_size") val queueSize: Int,
    @SerialName("estimated_wait") val estimatedWait: Int? = null
) : ServerMessage() {
    override val type: String = "matchmaking_update"
}

@Serializable
@SerialName("game_start")
data class GameStart(
    @SerialName("room_id") val roomId: String,
    val board: List<Int>,
    @SerialName("your_color") val yourColor: String,
    @SerialName("opponent_id") val opponentId: String,
    @SerialName("opponent_elo") val opponentElo: Int,
    @SerialName("opponent_country") val opponentCountry: String? = null,
    @SerialName("opponent_nickname") val opponentNickname: String? = null,
    @SerialName("opponent_rank_name") val opponentRankName: String = "Unknown",
    @SerialName("opponent_color") val opponentColor: String,
    @SerialName("next_turn") val nextTurn: String,
    @SerialName("move_number") val moveNumber: Int,
    @SerialName("move_numbers") val moveNumbers: List<Int> = emptyList()
) : ServerMessage() {
    override val type: String = "game_start"
}

@Serializable
@SerialName("your_turn")
data class YourTurn(
    @SerialName("room_id") val roomId: String,
    @SerialName("move_number") val moveNumber: Int,
    @SerialName("your_color") val yourColor: String,
    val board: List<Int>,
    @SerialName("time_limit") val timeLimit: Int = 60,
    @SerialName("remaining_time") val remainingTime: Float = 60f
) : ServerMessage() {
    override val type: String = "your_turn"
}

@Serializable
@SerialName("opponent_moved")
data class OpponentMoved(
    @SerialName("room_id") val roomId: String,
    @SerialName("move_number") val moveNumber: Int,
    val x: Int,
    val y: Int,
    val board: List<Int>,
    @SerialName("next_turn") val nextTurn: String,
    val winner: String? = null,
    @SerialName("move_time") val moveTime: Float = 0f
) : ServerMessage() {
    override val type: String = "opponent_moved"
}

@Serializable
@SerialName("move_ok")
data class MoveOk(
    @SerialName("room_id") val roomId: String,
    @SerialName("move_number") val moveNumber: Int
) : ServerMessage() {
    override val type: String = "move_ok"
}

@Serializable
@SerialName("game_over")
data class GameOver(
    @SerialName("room_id") val roomId: String,
    val winner: String,
    val reason: String,
    @SerialName("final_board") val finalBoard: List<Int>,
    @SerialName("winning_line") val winningLine: List<Int>?,
    @SerialName("ad_bonus_available") val adBonusAvailable: Boolean,
    @SerialName("elo_before") val eloBefore: Int,
    @SerialName("base_change") val baseChange: Int,
    val bonus: Int,
    @SerialName("elo_after") val eloAfter: Int,
) : ServerMessage() {
    override val type: String = "game_over"
}

@Serializable
@SerialName("game_state")
data class GameStateMessage(
    @SerialName("room_id") val roomId: String,
    val board: List<Int>,
    @SerialName("next_player") val nextPlayer: Int,
    @SerialName("last_move") val lastMove: List<Int>? = null,
    @SerialName("move_number") val moveNumber: Int,
    @SerialName("player_black") val playerBlack: String,
    @SerialName("player_white") val playerWhite: String,
    @SerialName("black_elo") val blackElo: Int,
    @SerialName("white_elo") val whiteElo: Int,
    @SerialName("game_over") val gameOver: Boolean,
    val winner: String? = null
) : ServerMessage() {
    override val type: String = "game_state"

    // Helper to convert List<Int>? to Point?
    fun getLastMovePoint(): Point? {
        return lastMove?.let { coords ->
            if (coords.size >= 2) Point(coords[0], coords[1]) else null
        }
    }
}

@Serializable
@SerialName("pong")
data class Pong(
    val timestamp: Long
) : ServerMessage() {
    override val type: String = "pong"
}

@Serializable
@SerialName("stats_response")
data class StatsResponse(
    @SerialName("player_id") val playerId: String,
    val elo: Int,
    val wins: Int,
    val losses: Int,
    val draws: Int,
    val streak: Int,
    @SerialName("max_streak") val maxStreak: Int,
    @SerialName("rank_name") val rankName: String,
    val country: String? = null
) : ServerMessage() {
    override val type: String = "stats_response"
}

@Serializable
@SerialName("leaderboard_response")
data class LeaderboardResponse(
    val players: List<LeaderboardEntry>
) : ServerMessage() {
    override val type: String = "leaderboard_response"
}

@Serializable
@SerialName("game_history_response")
data class GameHistoryResponse(
    val games: List<GameHistoryEntry>
) : ServerMessage() {
    override val type: String = "game_history_response"
}

@Serializable
@SerialName("list_pending_games_response")
data class ListPendingGamesResponse(
    val games: List<PendingGameInfo>
) : ServerMessage() {
    override val type: String = "list_pending_games_response"
}

@Serializable
@SerialName("reconnect_response")
data class ReconnectResponse(
    @SerialName("game_id") val gameId: String,
    @SerialName("game_state") val gameState: GameStateWrapper?
) : ServerMessage() {
    override val type: String = "reconnect_response"
}

@Serializable
sealed class GameStateWrapper {
    @Serializable
    @SerialName("game_start")
    data class GameStartState(
        @SerialName("room_id") val roomId: String,
        val board: List<Int>,
        @SerialName("your_color") val yourColor: String,
        @SerialName("opponent_id") val opponentId: String,
        @SerialName("opponent_elo") val opponentElo: Int,
        @SerialName("opponent_country") val opponentCountry: String?,
        @SerialName("opponent_nickname") val opponentNickname: String?,
        @SerialName("opponent_rank_name") val opponentRankName: String,
        @SerialName("opponent_color") val opponentColor: String,
        @SerialName("next_turn") val nextTurn: String,
        @SerialName("move_number") val moveNumber: Int,
        @SerialName("move_numbers") val moveNumbers: List<Int>
    ) : GameStateWrapper()

    @Serializable
    @SerialName("game_over")
    data class GameOverState(
        @SerialName("room_id") val roomId: String,
        val winner: String,
        val reason: String,
        @SerialName("final_board") val finalBoard: List<Int>,
        @SerialName("ad_bonus_available") val adBonusAvailable: Boolean,
        @SerialName("new_elo_black") val newEloBlack: Int,
        @SerialName("new_elo_white") val newEloWhite: Int,
        @SerialName("winning_line") val winningLine: List<Int>? = null
    ) : GameStateWrapper()
}

@Serializable
@SerialName("spectator_joined")
data class SpectatorJoined(
    @SerialName("room_id") val roomId: String,
    @SerialName("spectator_id") val spectatorId: String,
    @SerialName("spectator_count") val spectatorCount: Int
) : ServerMessage() {
    override val type: String = "spectator_joined"
}

@Serializable
@SerialName("spectator_game_start")
data class SpectatorGameStart(
    @SerialName("room_id") val roomId: String,
    val board: List<Int>,
    @SerialName("player_black") val playerBlack: String,
    @SerialName("player_white") val playerWhite: String,
    @SerialName("elo_black") val eloBlack: Int,
    @SerialName("elo_white") val eloWhite: Int,
    @SerialName("next_turn") val nextTurn: String,
    @SerialName("move_number") val moveNumber: Int,
    @SerialName("game_over") val gameOver: Boolean,
    val winner: String? = null
) : ServerMessage() {
    override val type: String = "spectator_game_start"
}

@Serializable
@SerialName("spectator_game_over")
data class SpectatorGameOver(
    @SerialName("room_id") val roomId: String,
    val winner: String,
    val reason: String,
    @SerialName("final_board") val finalBoard: List<Int>,
    @SerialName("new_elo_black") val newEloBlack: Int,
    @SerialName("new_elo_white") val newEloWhite: Int
) : ServerMessage() {
    override val type: String = "spectator_game_over"
}

@Serializable
@SerialName("turn_info")
data class TurnInfo(
    @SerialName("room_id") val roomId: String,
    @SerialName("next_player") val nextPlayer: String,
    @SerialName("can_move") val canMove: Boolean
) : ServerMessage() {
    override val type: String = "turn_info"
}

@Serializable
@SerialName("ad_bonus_applied")
data class AdBonusApplied(
    @SerialName("game_id") val gameId: String,
    val multiplier: Double,
    @SerialName("base_change") val baseChange: Int,
    val bonus: Int,
    @SerialName("elo_before") val eloBefore: Int,
    @SerialName("elo_after") val eloAfter: Int,
    val outcome: String
) : ServerMessage() {
    override val type: String = "ad_bonus_applied"
}

@Serializable
data class LeaderboardEntry(
    val rank: Int,
    @SerialName("player_id") val playerId: String,
    val elo: Int,
    val wins: Int,
    val losses: Int,
    val draws: Int,
    val country: String? = null
)

@Serializable
data class GameHistoryEntry(
    @SerialName("game_id") val gameId: String,
    @SerialName("opponent_id") val opponentId: String,
    @SerialName("opponent_elo") val opponentElo: Int,
    val result: String,
    @SerialName("elo_change") val eloChange: Int,
    val rules: String,
    @SerialName("move_count") val moveCount: Int,
    @SerialName("created_at") val createdAt: String
)

@Serializable
data class Point(
    val x: Int,
    val y: Int
)

@Serializable
data class PendingGameInfo(
    @SerialName("game_id") val gameId: String,
    val board: List<Int>,
    @SerialName("your_color") val yourColor: String,
    @SerialName("opponent_id") val opponentId: String,
    @SerialName("opponent_elo") val opponentElo: Int,
    @SerialName("opponent_country") val opponentCountry: String?,
    @SerialName("opponent_nickname") val opponentNickname: String?,
    @SerialName("opponent_rank_name") val opponentRankName: String,
    @SerialName("next_turn") val nextTurn: String,
    @SerialName("move_number") val moveNumber: Int,
    @SerialName("remaining_seconds") val remainingSeconds: Int?
)

@Serializable
@SerialName("nickname_enabled")
data class NicknameEnabled(
    val success: Boolean,
    val message: String
) : ServerMessage() {
    override val type: String = "nickname_enabled"
}

@Serializable
@SerialName("nickname_set")
data class NicknameSet(
    val success: Boolean,
    val nickname: String? = null,
    val message: String
) : ServerMessage() {
    override val type: String = "nickname_set"
}
