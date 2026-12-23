package app.simple.launcher.ui

import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.simple.launcher.Contact
import app.simple.launcher.calls.MissedCall
import app.simple.launcher.calls.MissedCallItem
import app.simple.launcher.phone.Unreachable
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "fr-rFR-w411dp-h891dp-xxhdpi")
class HomeUnreachableTest {
    @get:Rule val rule = createComposeRule()
    private val now = 1_800_000_000_000L
    private val call = MissedCallItem(MissedCall("Marie", now), Contact(1, "Marie", "0600000001", null))
    private val asked = mutableListOf<Unreachable>()

    private fun settle() {
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(SETTLE_MS + 100)
        rule.waitForIdle()
    }

    /** The banner may come up just as a finger comes down for something else. */
    @Test
    fun aTouchTooEarlyDoesNothing() {
        rule.mainClock.autoAdvance = false
        rule.setContent { HomeScreen("Jean-Pierre", unreachable = Unreachable.MUTED, onRepair = { asked += it }) }
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithText("Remettre le son", useUnmergedTree = true).performClick()
        rule.mainClock.advanceTimeByFrame()
        assertEquals(emptyList<Unreachable>(), asked)
    }

    @Test
    fun theRepairIsSaidWithoutAnyButton() {
        rule.setContent { HomeScreen("Jean-Pierre", unreachable = Unreachable.SOUND_BACK) }
        rule.onNodeWithText("Le son est remis", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("Remettre le son", useUnmergedTree = true).assertDoesNotExist()
    }

    /** "Écouter" becomes "Arrêter" under the finger: a double tap listens, it does not stop at once. */
    @Test
    fun aDoubleTapOnListenDoesNotStopIt() {
        var speaking by mutableStateOf(false)
        var touched = 0
        rule.setContent { val touch = settled(speaking) { touched++; speaking = !speaking }; Button(touch) { Text(if (speaking) "Arrêter" else "Écouter") } }
        rule.mainClock.autoAdvance = false
        rule.onNodeWithText("Écouter").performClick()
        rule.mainClock.advanceTimeByFrame()
        rule.mainClock.advanceTimeByFrame()
        rule.onNodeWithText("Arrêter").performClick()
        assertEquals(1, touched)
        rule.mainClock.advanceTimeBy(SETTLE_MS + 100)
        rule.onNodeWithText("Arrêter").performClick()
        assertEquals(2, touched)
    }

    @Test
    fun aMutedPhoneIsRepairedWithOneButton() {
        rule.setContent { HomeScreen("Jean-Pierre", unreachable = Unreachable.MUTED, onRepair = { asked += it }) }
        rule.onNodeWithText("Le son est coupé", useUnmergedTree = true).assertIsDisplayed()
        settle()
        rule.onNodeWithText("Remettre le son", useUnmergedTree = true).performClick()
        assertEquals(listOf(Unreachable.MUTED), asked)
    }

    @Test
    @Config(qualifiers = "fr-rFR-w320dp-h568dp-xhdpi")
    fun onASmallPhoneTheWholeCardIsTheButton() {
        rule.setContent { HomeScreen("Jean-Pierre", unreachable = Unreachable.AIRPLANE, onRepair = { asked += it }) }
        rule.onNodeWithText("Mes photos").assertIsDisplayed()
        settle()
        rule.onNodeWithText("Personne ne peut vous appeler", useUnmergedTree = true).performClick()
        assertEquals(listOf(Unreachable.AIRPLANE), asked)
    }

    @Test
    fun theSilentModeSendsToTheSettingAndSaysSo() {
        rule.setContent { HomeScreen("Jean-Pierre", unreachable = Unreachable.SILENCED, onRepair = { asked += it }) }
        rule.onNodeWithText("Le son est coupé", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("Remettre le son", useUnmergedTree = true).assertDoesNotExist()
        settle()
        rule.onNodeWithText("Réparer", useUnmergedTree = true).performClick()
        assertEquals(listOf(Unreachable.SILENCED), asked)
    }

    @Test
    fun aMissedCallComesBeforeTheSound() {
        rule.setContent { HomeScreen("Jean-Pierre", missedCall = call, nowMs = now, unreachable = Unreachable.MUTED) }
        rule.onNodeWithText("Marie", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("Le son est coupé", useUnmergedTree = true).assertDoesNotExist()
    }

    /** Calling back cannot work in airplane mode. */
    @Test
    fun airplaneModeComesBeforeAMissedCall() {
        rule.setContent { HomeScreen("Jean-Pierre", missedCall = call, nowMs = now, unreachable = Unreachable.AIRPLANE) }
        rule.onNodeWithText("Personne ne peut vous appeler", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("Rappeler", useUnmergedTree = true).assertDoesNotExist()
    }
}
