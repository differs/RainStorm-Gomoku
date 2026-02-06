package com.gomoku.client.domain.model

data class LocalGameState(
    val board: Board = Board(size = 15),
    val currentPlayer: Stone = Stone.BLACK,
    val moveHistory: List<MoveRecord> = emptyList(),
    val gameResult: LocalGameResult? = null,
    val isGameOver: Boolean = false,
    val selectedColor: Stone? = null,
    val aiDifficulty: AIDifficulty? = null,
    val bonusMode: Boolean = false,
    val bonusUsed: Boolean = false
) {
    val isBlackTurn: Boolean get() = currentPlayer == Stone.BLACK
    val isWhiteTurn: Boolean get() = currentPlayer == Stone.WHITE

    val lastMovesHistory: List<Point> get() = moveHistory.takeLast(20).map { it.point }

    val moveNumbers: Map<Point, Int> get() = moveHistory.associate { it.point to it.moveNumber }

    fun placeStone(point: Point): LocalGameState {
        if (isGameOver) return this
        if (!board.isValidMove(point)) return this

        val newBoard = board.placeStone(point, currentPlayer)
        val newHistory = moveHistory + MoveRecord(point, currentPlayer, moveHistory.size + 1)

        val winResult = checkWin(newBoard, point, currentPlayer)
        val drawResult = if (newBoard.isFull()) LocalGameResult.DRAW else null

        val result = when {
            winResult != null -> winResult
            drawResult != null -> drawResult
            else -> null
        }

        return copy(
            board = newBoard,
            currentPlayer = currentPlayer.opponent(),
            moveHistory = newHistory,
            gameResult = result,
            isGameOver = result != null
        )
    }

    fun passTurn(): LocalGameState {
        if (isGameOver) return this
        return copy(currentPlayer = currentPlayer.opponent())
    }

    private fun checkWin(board: Board, lastMove: Point, player: Stone): LocalGameResult? {
        val directions = listOf(
            Pair(0, 1),
            Pair(1, 0),
            Pair(1, 1),
            Pair(1, -1)
        )

        for ((dr, dc) in directions) {
            var count = 1

            var r = lastMove.y + dr
            var c = lastMove.x + dc
            while (r in 0 until board.size && c in 0 until board.size &&
                   board.getStone(Point(c, r)) == player) {
                count++
                r += dr
                c += dc
            }

            r = lastMove.y - dr
            c = lastMove.x - dc
            while (r in 0 until board.size && c in 0 until board.size &&
                   board.getStone(Point(c, r)) == player) {
                count++
                r -= dr
                c -= dc
            }

            if (count >= 5) {
                return when (player) {
                    Stone.BLACK -> LocalGameResult.BLACK_WIN
                    Stone.WHITE -> LocalGameResult.WHITE_WIN
                    else -> null
                }
            }
        }

        return null
    }

    private fun Board.isFull(): Boolean {
        return cells.all { row -> row.all { it != null } }
    }

    private fun Stone.opponent(): Stone {
        return when (this) {
            Stone.BLACK -> Stone.WHITE
            Stone.WHITE -> Stone.BLACK
            else -> Stone.EMPTY
        }
    }
}

data class MoveRecord(
    val point: Point,
    val player: Stone,
    val moveNumber: Int
)

enum class LocalGameResult {
    BLACK_WIN,
    WHITE_WIN,
    DRAW
}

enum class GameMode {
    LOCAL_PVP,
    LOCAL_AI,
    ONLINE,
    SPECTATOR
}

enum class AIDifficulty {
    EASY,
    MEDIUM,
    HARD
}
