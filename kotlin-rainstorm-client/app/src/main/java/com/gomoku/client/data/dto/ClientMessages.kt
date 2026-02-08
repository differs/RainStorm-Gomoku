package com.gomoku.client.data.dto

import kotlinx.serialization.EncodeDefault
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@Serializable
sealed class ClientMessage {
    abstract val timestamp: Long?

    @Serializable
    @SerialName("handshake")
    data class Handshake(
        @SerialName("public_key") val publicKey: String,
        override val timestamp: Long? = null
    ) : ClientMessage()

    @Serializable
    @SerialName("create_room")
    data class CreateRoom(
        @SerialName("variant") val variant: String,
        override val timestamp: Long? = null
    ) : ClientMessage()

    @Serializable
    @SerialName("join_room")
    data class JoinRoom(
        @SerialName("room_id") val roomId: String,
        override val timestamp: Long? = null
    ) : ClientMessage()

    @Serializable
    @SerialName("quick_match")
    data class QuickMatch(
        @SerialName("variant") val variant: String,
        override val timestamp: Long? = null
    ) : ClientMessage()

    @Serializable
    @SerialName("cancel_match")
    data object CancelMatch : ClientMessage() {
        @EncodeDefault(EncodeDefault.Mode.NEVER) override val timestamp: Long? = null
    }

    @Serializable
    @SerialName("make_move")
    data class MakeMove(
        @SerialName("room_id") val roomId: String,
        val x: Int,
        val y: Int,
        override val timestamp: Long? = null
    ) : ClientMessage()

    @Serializable
    @SerialName("resign")
    data class Resign(
        @SerialName("room_id") val roomId: String,
        override val timestamp: Long? = null
    ) : ClientMessage()

    @Serializable
    @SerialName("ping")
    data class Ping(
        override val timestamp: Long? = null
    ) : ClientMessage()

    @Serializable
    @SerialName("get_stats")
    data class GetStats(
        @SerialName("player_id") val playerId: String? = null,
        override val timestamp: Long? = null
    ) : ClientMessage()

    @Serializable
    @SerialName("get_leaderboard")
    data class GetLeaderboard(
        val limit: Int? = null,
        override val timestamp: Long? = null
    ) : ClientMessage()

    @Serializable
    @SerialName("get_game_history")
    data class GetGameHistory(
        @SerialName("player_id") val playerId: String? = null,
        val limit: Int? = null,
        override val timestamp: Long? = null
    ) : ClientMessage()

    @Serializable
    @SerialName("watch_room")
    data class WatchRoom(
        @SerialName("room_id") val roomId: String,
        override val timestamp: Long? = null
    ) : ClientMessage()

    @Serializable
    @SerialName("get_turn")
    data class GetTurn(
        @SerialName("room_id") val roomId: String,
        override val timestamp: Long? = null
    ) : ClientMessage()

    @Serializable
    @SerialName("request_ad_bonus")
    data object RequestAdBonus : ClientMessage() {
        @EncodeDefault(EncodeDefault.Mode.NEVER) override val timestamp: Long? = null
    }

    @Serializable
    @SerialName("resume_game")
    data object ResumeGame : ClientMessage() {
        @EncodeDefault(EncodeDefault.Mode.NEVER) override val timestamp: Long? = null
    }

    @Serializable
    @SerialName("list_pending_games")
    data object ListPendingGames : ClientMessage() {
        @EncodeDefault(EncodeDefault.Mode.NEVER) override val timestamp: Long? = null
    }

    @Serializable
    @SerialName("reconnect")
    data class Reconnect(
        @SerialName("game_id") val gameId: String,
        override val timestamp: Long? = null
    ) : ClientMessage()

    @Serializable
    @SerialName("enable_nickname")
    data object EnableNickname : ClientMessage() {
        @EncodeDefault(EncodeDefault.Mode.NEVER) override val timestamp: Long? = null
    }

    @Serializable
    @SerialName("set_nickname")
    data class SetNickname(
        val nickname: String,
        val signature: String,
        override val timestamp: Long? = null
    ) : ClientMessage()
}
