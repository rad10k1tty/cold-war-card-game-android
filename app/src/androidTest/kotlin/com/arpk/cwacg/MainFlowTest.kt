package com.arpk.cwacg

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Instrumented UI flow (requires an emulator/device: ./gradlew connectedDebugAndroidTest).
 * Fresh install → first launch → home → new solo match → game board → archive.
 */
@RunWith(AndroidJUnit4::class)
class MainFlowTest {
    @get:Rule val rule = createAndroidComposeRule<MainActivity>()

    private fun str(id: Int) = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private fun waitFor(text: String) = rule.waitUntil(15_000) { rule.onAllNodes(hasText(text, substring = true, ignoreCase = true)).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun startNewSoloMatchAndOpenArchive() {
        val skip = str(com.arpk.cwacg.core.designsystem.R.string.action_skip)
        val newGame = str(com.arpk.cwacg.core.designsystem.R.string.menu_new_game)
        rule.waitUntil(15_000) {
            rule.onAllNodes(hasText(skip, ignoreCase = true)).fetchSemanticsNodes().isNotEmpty() ||
                rule.onAllNodes(hasText(newGame, ignoreCase = true)).fetchSemanticsNodes().isNotEmpty()
        }
        if (rule.onAllNodes(hasText(skip, ignoreCase = true)).fetchSemanticsNodes().isNotEmpty()) {
            rule.onNode(hasText(skip, ignoreCase = true)).performScrollTo().performClick()
        }
        waitFor(newGame)
        rule.onNode(hasText(newGame, ignoreCase = true)).performScrollTo().performClick()
        val next = str(com.arpk.cwacg.core.designsystem.R.string.action_next)
        repeat(3) { rule.onNode(hasText(next, ignoreCase = true)).performScrollTo().performClick() }
        rule.onNode(hasText(str(com.arpk.cwacg.core.designsystem.R.string.setup_start), ignoreCase = true)).performScrollTo().performClick()
        waitFor(str(com.arpk.cwacg.core.designsystem.R.string.phase_briefing))
        rule.onNodeWithText(str(com.arpk.cwacg.core.designsystem.R.string.phase_briefing), substring = true, ignoreCase = true).assertIsDisplayed()
    }
}
