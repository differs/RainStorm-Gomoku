package com.gomoku.client.robot

import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import com.gomoku.client.presentation.ui.MainActivity
import androidx.test.ext.junit.rules.ActivityScenarioRule

/**
 * 基础Robot类
 */
abstract class GomokuRobot(
    protected val composeTestRule: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>
) {
    protected fun waitFor(millis: Long) {
        Thread.sleep(millis)
    }

    fun clickOn(text: String) {
        composeTestRule.onNodeWithText(text).performClick()
        waitFor(200)
    }

    fun verifyExists(text: String) {
        composeTestRule.onNodeWithText(text).assertExists()
    }

    fun verifyIsDisplayed(text: String) {
        composeTestRule.onNodeWithText(text).assertIsDisplayed()
    }
}

class SplashRobot(
    composeTestRule: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>
) : GomokuRobot(composeTestRule) {

    fun waitForSplashComplete(): ModeSelectionRobot {
        waitFor(3000)
        return ModeSelectionRobot(composeTestRule)
    }
}

class ModeSelectionRobot(
    composeTestRule: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>
) : GomokuRobot(composeTestRule) {

    init {
        verifyExists("Local Game")
    }

    fun clickLocalGame(): LocalGameSetupRobot {
        clickOn("Local Game")
        return LocalGameSetupRobot(composeTestRule)
    }

    fun clickOnlineGame(): MatchmakingRobot {
        clickOn("Online Game")
        return MatchmakingRobot(composeTestRule)
    }

    fun clickPlayVsAI(): AIDifficultyRobot {
        clickOn("Play vs AI")
        return AIDifficultyRobot(composeTestRule)
    }

    fun clickAccountSettings(): AccountSettingsRobot {
        clickOn("Account Settings")
        return AccountSettingsRobot(composeTestRule)
    }

    fun verifyAllElementsDisplayed() {
        verifyIsDisplayed("Local Game")
        verifyIsDisplayed("Online Game")
        verifyIsDisplayed("Play vs AI")
    }
}

class AIDifficultyRobot(
    composeTestRule: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>
) : GomokuRobot(composeTestRule) {

    fun selectEasy(): LocalGameSetupRobot {
        clickOn("Easy")
        return LocalGameSetupRobot(composeTestRule)
    }

    fun selectMedium(): LocalGameSetupRobot {
        clickOn("Medium")
        return LocalGameSetupRobot(composeTestRule)
    }

    fun selectHard(): LocalGameSetupRobot {
        clickOn("Hard")
        return LocalGameSetupRobot(composeTestRule)
    }
}

class LocalGameSetupRobot(
    composeTestRule: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>
) : GomokuRobot(composeTestRule) {

    fun clickNewGame(): BoardRobot {
        clickOn("New Game")
        return BoardRobot(composeTestRule)
    }

    fun verifySetupElements() {
        verifyIsDisplayed("New Game")
    }
}

class MatchmakingRobot(
    composeTestRule: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>
) : GomokuRobot(composeTestRule) {

    fun clickCancel(): ModeSelectionRobot {
        clickOn("Cancel")
        return ModeSelectionRobot(composeTestRule)
    }
}

class BoardRobot(
    composeTestRule: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>
) : GomokuRobot(composeTestRule) {

    fun clickUndo(): BoardRobot {
        clickOn("Undo")
        return this
    }

    fun clickNewGame(): BoardRobot {
        clickOn("New Game")
        waitFor(500)
        return this
    }

    fun verifyCurrentPlayer(player: String) {
        verifyIsDisplayed("$player's Turn")
    }

    fun verifyGameInProgress() {
        verifyIsDisplayed("Black's Turn")
    }
}

class AccountSettingsRobot(
    composeTestRule: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>
) : GomokuRobot(composeTestRule) {

    fun clickBack(): ModeSelectionRobot {
        clickOn("Back")
        return ModeSelectionRobot(composeTestRule)
    }

    fun clickPrivacy(): PrivacyRobot {
        clickOn("Privacy")
        return PrivacyRobot(composeTestRule)
    }

    fun clickAbout(): AboutRobot {
        clickOn("About")
        return AboutRobot(composeTestRule)
    }

    fun clickOnlinePlay(): MatchmakingRobot {
        clickOn("Online Game")
        return MatchmakingRobot(composeTestRule)
    }
}

class PrivacyRobot(
    composeTestRule: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>
) : GomokuRobot(composeTestRule) {

    fun clickBack(): AccountSettingsRobot {
        clickOn("Back")
        return AccountSettingsRobot(composeTestRule)
    }
}

class AboutRobot(
    composeTestRule: AndroidComposeTestRule<ActivityScenarioRule<MainActivity>, MainActivity>
) : GomokuRobot(composeTestRule) {

    fun clickBack(): AccountSettingsRobot {
        clickOn("Back")
        return AccountSettingsRobot(composeTestRule)
    }
}
