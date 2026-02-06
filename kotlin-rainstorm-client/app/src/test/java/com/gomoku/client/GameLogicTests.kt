package com.gomoku.client

import com.gomoku.client.domain.model.*
import org.junit.Assert.*
import org.junit.Test

class GameLogicTest {

    @Test
    fun `five in a row horizontal win detection`() {
        val board = Board(size = 15)
        val boardWithLine = (0 until 5).fold(board) { acc, x ->
            acc.placeStone(Point(x, 7), Stone.BLACK)
        }

        assertTrue(hasFiveInRow(boardWithLine, Stone.BLACK))
    }

    @Test
    fun `five in a row vertical win detection`() {
        val board = Board(size = 15)
        val boardWithLine = (0 until 5).fold(board) { acc, y ->
            acc.placeStone(Point(7, y), Stone.WHITE)
        }

        assertTrue(hasFiveInRow(boardWithLine, Stone.WHITE))
    }

    @Test
    fun `five in a row diagonal win detection`() {
        val board = Board(size = 15)
        val boardWithLine = (0 until 5).fold(board) { acc, i ->
            acc.placeStone(Point(7 + i, 7 + i), Stone.BLACK)
        }

        assertTrue(hasFiveInRow(boardWithLine, Stone.BLACK))
    }

    @Test
    fun `five in a row anti-diagonal win detection`() {
        val board = Board(size = 15)
        val boardWithLine = (0 until 5).fold(board) { acc, i ->
            acc.placeStone(Point(10 - i, 7 + i), Stone.WHITE)
        }

        assertTrue(hasFiveInRow(boardWithLine, Stone.WHITE))
    }

    @Test
    fun `no win on incomplete line`() {
        val board = Board(size = 15)
        val boardWithPartial = (0 until 4).fold(board) { acc, x ->
            acc.placeStone(Point(x, 7), Stone.BLACK)
        }

        assertFalse(hasFiveInRow(boardWithPartial, Stone.BLACK))
    }

    @Test
    fun `no win on interrupted line`() {
        val board = Board(size = 15)
        val boardWithGap = (0 until 5).fold(board) { acc, x ->
            val stone = if (x == 2) Stone.WHITE else Stone.BLACK
            acc.placeStone(Point(x, 7), stone)
        }

        assertFalse(hasFiveInRow(boardWithGap, Stone.BLACK))
    }

    private fun hasFiveInRow(board: Board, stone: Stone): Boolean {
        val directions = listOf(
            Pair(1, 0),   // Horizontal
            Pair(0, 1),   // Vertical
            Pair(1, 1),   // Diagonal
            Pair(1, -1)   // Anti-diagonal
        )

        for (y in 0 until board.size) {
            for (x in 0 until board.size) {
                if (board.getStone(Point(x, y)) != stone) continue

                for ((dx, dy) in directions) {
                    var count = 0
                    var cx = x
                    var cy = y

                    while (cx in 0 until board.size &&
                           cy in 0 until board.size &&
                           board.getStone(Point(cx, cy)) == stone) {
                        count++
                        cx += dx
                        cy += dy
                    }

                    if (count >= 5) return true
                }
            }
        }
        return false
    }
}

class GameRulesTest {

    @Test
    fun `default rules are correct`() {
        val rules = GameRules()

        assertEquals(15, rules.boardSize)
        assertEquals(GameVariant.FREESTYLE, rules.variant)
        assertEquals(300, rules.timeoutSeconds)
        assertEquals(-20, rules.forfeitPenalty)
    }

    @Test
    fun `renju variant can be set`() {
        val rules = GameRules(variant = GameVariant.RENJU)

        assertEquals(GameVariant.RENJU, rules.variant)
    }
}

class MatchmakingStateTest {

    @Test
    fun `default state is idle`() {
        val state = MatchmakingState()

        assertEquals(MatchmakingStatus.IDLE, state.status)
        assertEquals(0, state.waitTimeSeconds)
    }

    @Test
    fun `searching state can be set`() {
        val state = MatchmakingState(
            status = MatchmakingStatus.SEARCHING,
            waitTimeSeconds = 30
        )

        assertEquals(MatchmakingStatus.SEARCHING, state.status)
        assertEquals(30, state.waitTimeSeconds)
    }
}

class ConnectionStateTest {

    @Test
    fun `default state is disconnected`() {
        val state = ConnectionState()

        assertEquals(ConnectionStatus.DISCONNECTED, state.status)
        assertNull(state.lastError)
    }

    @Test
    fun `error state contains message`() {
        val state = ConnectionState(
            status = ConnectionStatus.ERROR,
            lastError = "Connection timeout"
        )

        assertEquals(ConnectionStatus.ERROR, state.status)
        assertEquals("Connection timeout", state.lastError)
    }
}
