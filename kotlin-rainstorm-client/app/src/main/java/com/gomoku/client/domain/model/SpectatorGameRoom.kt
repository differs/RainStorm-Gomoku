package com.gomoku.client.domain.model

data class SpectatorGameRoom(
    val id: String,
    val board: Board,
    val playerBlack: String,
    val playerWhite: String,
    val eloBlack: Int,
    val eloWhite: Int,
    val nextPlayer: Stone,
    val moveNumber: Int,
    val gameOver: Boolean,
    val winner: Stone?
) {
    val isGameOver: Boolean get() = gameOver

    val winnerName: String?
        get() = when (winner) {
            Stone.BLACK -> playerBlack
            Stone.WHITE -> playerWhite
            else -> null
        }
}
