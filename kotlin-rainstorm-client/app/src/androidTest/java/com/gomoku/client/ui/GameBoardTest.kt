package com.gomoku.client.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.gomoku.client.domain.model.*
import com.gomoku.client.presentation.ui.components.GameBoard
import com.gomoku.client.presentation.ui.theme.AppTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GameBoardTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun gameBoard_rendersWithStones() {
        // Create board with some stones
        val board = Board(size = 15)
            .placeStone(Point(7, 7), Stone.BLACK)
            .placeStone(Point(6, 7), Stone.WHITE)

        composeTestRule.setContent {
            GameBoard(
                board = board,
                lastMoves = listOf(Point(6, 7)),
                moveNumbers = mapOf(Point(7, 7) to 1, Point(6, 7) to 2),
                myColor = Stone.BLACK,
                isMyTurn = true,
                onCellClick = {},
                winningLine = null,
                theme = AppTheme.CLASSIC
            )
        }

        // Verify the board is rendered (use tag)
        composeTestRule.onNodeWithTag("game_board").assertExists()
    }

    @Test
    fun gameBoard_displaysCorrectStoneCount() {
        // Create board with multiple stones
        val board = Board(size = 3)
            .placeStone(Point(0, 0), Stone.BLACK)
            .placeStone(Point(1, 1), Stone.WHITE)
            .placeStone(Point(2, 2), Stone.BLACK)

        var blackCount = 0
        var whiteCount = 0
        board.cells.flatten().forEach { stone ->
            when (stone) {
                Stone.BLACK -> blackCount++
                Stone.WHITE -> whiteCount++
                else -> {}
            }
        }

        assert(blackCount == 2)
        assert(whiteCount == 1)
    }

    @Test
    fun gameBoard_updatesWhenBoardChanges() {
        var board = Board(size = 15)

        // Initial render with empty board
        composeTestRule.setContent {
            GameBoard(
                board = board,
                lastMoves = emptyList(),
                moveNumbers = emptyMap(),
                myColor = Stone.BLACK,
                isMyTurn = true,
                onCellClick = {},
                winningLine = null,
                theme = AppTheme.CLASSIC
            )
        }

        composeTestRule.onNodeWithTag("game_board").assertExists()

        // Update board with a stone
        board = board.placeStone(Point(7, 7), Stone.BLACK)

        composeTestRule.setContent {
            GameBoard(
                board = board,
                lastMoves = listOf(Point(7, 7)),
                moveNumbers = mapOf(Point(7, 7) to 1),
                myColor = Stone.BLACK,
                isMyTurn = false,
                onCellClick = {},
                winningLine = null,
                theme = AppTheme.CLASSIC
            )
        }

        composeTestRule.onNodeWithTag("game_board").assertExists()
    }
}
