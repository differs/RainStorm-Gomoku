package com.gomoku.client.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class SimpleComposeTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun simpleText_displaysCorrectly() {
        composeTestRule.setContent {
            MaterialTheme {
                Column {
                    Text("Test Button")
                    Text("Another Element")
                }
            }
        }

        composeTestRule.onNodeWithText("Test Button").assertIsDisplayed()
        composeTestRule.onNodeWithText("Another Element").assertIsDisplayed()
    }

    @Test
    fun gameElements_displayGameUI() {
        composeTestRule.setContent {
            MaterialTheme {
                Column {
                    Text("Black's Turn")
                    Text("New Game")
                    Text("Undo")
                }
            }
        }

        composeTestRule.onNodeWithText("Black's Turn").assertIsDisplayed()
        composeTestRule.onNodeWithText("New Game").assertIsDisplayed()
        composeTestRule.onNodeWithText("Undo").assertIsDisplayed()
    }
}
