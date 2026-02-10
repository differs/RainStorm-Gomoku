package com.gomoku.client

import com.gomoku.client.domain.model.*
import org.junit.Assert.*
import org.junit.Test

/**
 * 测试棋盘数据流 - 特别关注对手落子时数据的正确性
 */
class BoardRenderingTest {

    @Test
    fun `opponent move creates correct board state`() {
        // 模拟服务器返回的 flat board (1=black, 2=white, 0=empty)
        val serverBoard = mutableListOf<Int>()
        // 15x15 board = 225 cells
        repeat(225) { serverBoard.add(0) }
        // Place black stone at (7, 7) - player move
        serverBoard[7 * 15 + 7] = 1
        // Place white stone at (7, 8) - opponent move
        serverBoard[8 * 15 + 7] = 2

        val board = Board.fromFlatList(serverBoard, 15)

        // Verify board state
        assertEquals(Stone.BLACK, board.getStone(Point(7, 7)))
        assertEquals(Stone.WHITE, board.getStone(Point(7, 8)))

        // Count stones
        val blackCount = board.cells.flatten().count { it == Stone.BLACK }
        val whiteCount = board.cells.flatten().count { it == Stone.WHITE }
        val emptyCount = board.cells.flatten().count { it == Stone.EMPTY }

        assertEquals(1, blackCount)
        assertEquals(1, whiteCount)
        assertEquals(223, emptyCount)
    }

    @Test
    fun `board copy preserves all cells`() {
        val original = Board.fromFlatList(
            listOf(
                1, 0, 0,
                0, 2, 0,
                0, 0, 1
            ), 3
        )

        // Create a new board by copying
        val copy = original.copy()

        // Verify all cells are preserved
        assertEquals(original.getStone(Point(0, 0)), copy.getStone(Point(0, 0)))
        assertEquals(original.getStone(Point(1, 1)), copy.getStone(Point(1, 1)))
        assertEquals(original.getStone(Point(2, 2)), copy.getStone(Point(2, 2)))
    }

    @Test
    fun `game room copy updates board correctly`() {
        val initialGame = GameRoom(
            id = "test-game",
            playerBlack = "black",
            playerWhite = "white",
            board = Board(size = 15),
            nextPlayer = Stone.BLACK,
            moveNumber = 0,
            lastMove = null,
            rules = GameRules(),
            myColor = Stone.BLACK,
            opponentId = "opponent",
            opponentElo = 1500,
            opponentRankName = "Beginner",
            opponentCountry = null
        )

        // Simulate opponent moved
        val newBoard = Board.fromFlatList(
            (0..224).map { if (it == 7 * 15 + 7) 1 else 0 }, // Black at (7,7)
            15
        ).let { board ->
            // Add white stone at (6, 7) - opponent's first move
            board.placeStone(Point(6, 7), Stone.WHITE)
        }

        val updatedGame = initialGame.copy(
            board = newBoard,
            moveNumber = 1,
            lastMove = Point(6, 7)
        )

        // Verify update
        assertEquals(1, updatedGame.moveNumber)
        assertEquals(Point(6, 7), updatedGame.lastMove)
        assertEquals(Stone.WHITE, updatedGame.board.getStone(Point(6, 7)))
        assertEquals(Stone.BLACK, updatedGame.board.getStone(Point(7, 7)))
    }

    @Test
    fun `move number tracking is consistent`() {
        val flatBoard = mutableListOf<Int>()
        repeat(225) { flatBoard.add(0) }

        // Add 5 moves
        val moves = listOf(
            Point(7, 7) to 1,   // Move 1
            Point(6, 7) to 2,   // Move 2
            Point(8, 7) to 3,   // Move 3
            Point(6, 6) to 4,   // Move 4
            Point(8, 6) to 5    // Move 5
        )

        var board = Board(size = 15)
        val moveNumbers = mutableMapOf<Point, Int>()

        moves.forEach { (point, moveNum) ->
            val stone = if (moveNum % 2 == 1) Stone.BLACK else Stone.WHITE
            board = board.placeStone(point, stone)
            moveNumbers[point] = moveNum
        }

        val blackCount = board.cells.flatten().count { it == Stone.BLACK }
        val whiteCount = board.cells.flatten().count { it == Stone.WHITE }

        assertEquals(3, blackCount)
        assertEquals(2, whiteCount)
        assertEquals(5, blackCount + whiteCount)
        assertEquals(5, moveNumbers.size)
    }

    @Test
    fun `last moves history maintains correct order`() {
        val history = mutableListOf<Point>()

        // Simulate moves
        history.add(Point(7, 7))  // Move 1
        history.add(Point(6, 7))  // Move 2
        history.add(Point(8, 7))  // Move 3
        history.add(Point(6, 6))  // Move 4

        // Take last 2 for display
        val lastTwo = history.takeLast(2)

        assertEquals(2, lastTwo.size)
        assertEquals(Point(8, 7), lastTwo[0])
        assertEquals(Point(6, 6), lastTwo[1])
    }
}
