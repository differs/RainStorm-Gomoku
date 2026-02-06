package com.gomoku.client

import com.gomoku.client.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class BoardTest {

    @Test
    fun `board initializes with empty cells`() {
        val board = Board(size = 15)
        assertEquals(15, board.size)
        assertEquals(15, board.cells.size)
        assertTrue(board.cells.all { row -> row.all { it == Stone.EMPTY } })
    }

    @Test
    fun `place stone updates board correctly`() {
        val board = Board(size = 15)
        val point = Point(7, 7)
        val newBoard = board.placeStone(point, Stone.BLACK)

        assertEquals(Stone.BLACK, newBoard.getStone(point))
        assertEquals(Stone.EMPTY, board.getStone(point))
    }

    @Test
    fun `isValidMove returns true for empty cell`() {
        val board = Board(size = 15)
        assertTrue(board.isValidMove(Point(7, 7)))
    }

    @Test
    fun `isValidMove returns false for occupied cell`() {
        val board = Board(size = 15).placeStone(Point(7, 7), Stone.BLACK)
        assertFalse(board.isValidMove(Point(7, 7)))
    }

    @Test
    fun `isValidMove returns false for out of bounds`() {
        val board = Board(size = 15)
        assertFalse(board.isValidMove(Point(-1, 7)))
        assertFalse(board.isValidMove(Point(15, 7)))
        assertFalse(board.isValidMove(Point(7, -1)))
        assertFalse(board.isValidMove(Point(7, 15)))
    }

    @Test
    fun `board converts to flat list correctly`() {
        val board = Board(size = 3)
        val boardWithStones = board
            .placeStone(Point(0, 0), Stone.BLACK)
            .placeStone(Point(1, 1), Stone.WHITE)
            .placeStone(Point(2, 2), Stone.BLACK)

        val flatList = boardWithStones.toFlatList()

        assertEquals(9, flatList.size)
        assertEquals(Stone.BLACK.ordinal, flatList[0])
        assertEquals(Stone.WHITE.ordinal, flatList[4])
        assertEquals(Stone.BLACK.ordinal, flatList[8])
    }

    @Test
    fun `board creates from flat list correctly`() {
        val flatList = listOf(
            1, 0, 0,
            0, 2, 0,
            0, 0, 1
        )
        val board = Board.fromFlatList(flatList, 3)

        assertEquals(Stone.BLACK, board.getStone(Point(0, 0)))
        assertEquals(Stone.WHITE, board.getStone(Point(1, 1)))
        assertEquals(Stone.BLACK, board.getStone(Point(2, 2)))
    }
}

class PlayerTest {

    @Test
    fun `player total games calculated correctly`() {
        val player = Player(
            id = "test",
            publicKey = "key",
            wins = 10,
            losses = 5,
            draws = 3
        )

        assertEquals(18, player.totalGames)
    }

    @Test
    fun `player win rate calculated correctly`() {
        val player = Player(
            id = "test",
            publicKey = "key",
            wins = 2,
            losses = 2,
            draws = 1
        )

        assertEquals(0.4f, player.winRate, 0.01f)
    }

    @Test
    fun `player win rate is zero when no games`() {
        val player = Player(id = "test", publicKey = "key")

        assertEquals(0f, player.winRate, 0.01f)
    }
}

class GameVariantTest {

    @Test
    fun `fromString parses freestyle correctly`() {
        assertEquals(GameVariant.FREESTYLE, GameVariant.fromString("freestyle"))
        assertEquals(GameVariant.FREESTYLE, GameVariant.fromString("Freestyle"))
        assertEquals(GameVariant.FREESTYLE, GameVariant.fromString("FREESTYLE"))
    }

    @Test
    fun `fromString parses renju correctly`() {
        assertEquals(GameVariant.RENJU, GameVariant.fromString("renju"))
        assertEquals(GameVariant.RENJU, GameVariant.fromString("Renju"))
    }

    @Test
    fun `toServerString returns correct values`() {
        assertEquals("freestyle", GameVariant.FREESTYLE.toServerString())
        assertEquals("renju", GameVariant.RENJU.toServerString())
    }
}

class GameRoomTest {

    @Test
    fun `isMyTurn returns correct value`() {
        val game = createTestGame(myColor = Stone.BLACK, nextPlayer = Stone.BLACK)
        assertTrue(game.isMyTurn)

        val game2 = createTestGame(myColor = Stone.BLACK, nextPlayer = Stone.WHITE)
        assertFalse(game2.isMyTurn)
    }

    @Test
    fun `opponentColor returns correct value`() {
        val gameBlack = createTestGame(myColor = Stone.BLACK)
        assertEquals(Stone.WHITE, gameBlack.opponentColor)

        val gameWhite = createTestGame(myColor = Stone.WHITE)
        assertEquals(Stone.BLACK, gameWhite.opponentColor)
    }

    @Test
    fun `isGameOver returns correct value`() {
        val gameNotOver = createTestGame(outcome = null)
        assertFalse(gameNotOver.isGameOver)

        val gameOver = createTestGame(outcome = GameOutcome.WIN)
        assertTrue(gameOver.isGameOver)
    }

    private fun createTestGame(
        myColor: Stone = Stone.BLACK,
        nextPlayer: Stone = Stone.BLACK,
        outcome: GameOutcome? = null
    ): GameRoom {
        return GameRoom(
            id = "test",
            playerBlack = "black",
            playerWhite = "white",
            board = Board(),
            nextPlayer = nextPlayer,
            moveNumber = 1,
            lastMove = null,
            rules = GameRules(),
            myColor = myColor,
            opponentId = "opponent",
            opponentElo = 1500,
            opponentRankName = "Intermediate",
            opponentCountry = null,
            outcome = outcome
        )
    }
}
