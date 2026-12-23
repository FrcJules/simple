package app.simple.launcher.ui

import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.simple.launcher.Contact
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "fr-rFR-w411dp-h891dp-xxhdpi")
class HelpScreenTest {
    @get:Rule val rule = createComposeRule()

    /** The tile opens this screen under the finger: a double tap on it must not call anybody. */
    @Test
    fun theSecondTapOfADoubleTapCallsNobody() {
        val called = mutableListOf<Long>()
        rule.mainClock.autoAdvance = false
        rule.setContent { HelpScreen(listOf(Contact(1, "Marie", "0600000001", null)), onCall = { called += it.id }, onBack = {}) }
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithText("Appeler Marie", useUnmergedTree = true).performClick()
        rule.mainClock.advanceTimeByFrame()
        assertEquals(emptyList<Long>(), called)
        rule.mainClock.advanceTimeBy(SETTLE_MS + 100)
        rule.onNodeWithText("Appeler Marie", useUnmergedTree = true).performClick()
        rule.mainClock.advanceTimeByFrame()
        assertEquals(listOf(1L), called)
    }
}
