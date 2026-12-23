package app.simple.launcher.ui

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

    @Test
    fun aMutedPhoneIsRepairedWithOneButton() {
        rule.setContent { HomeScreen("Jean-Pierre", unreachable = Unreachable.MUTED, onRepair = { asked += it }) }
        rule.onNodeWithText("Le son est coupé", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("Remettre le son", useUnmergedTree = true).performClick()
        assertEquals(listOf(Unreachable.MUTED), asked)
    }

    @Test
    @Config(qualifiers = "fr-rFR-w320dp-h568dp-xhdpi")
    fun onASmallPhoneTheWholeCardIsTheButton() {
        rule.setContent { HomeScreen("Jean-Pierre", unreachable = Unreachable.AIRPLANE, onRepair = { asked += it }) }
        rule.onNodeWithText("Mes photos").assertIsDisplayed()
        rule.onNodeWithText("Personne ne peut vous appeler", useUnmergedTree = true).performClick()
        assertEquals(listOf(Unreachable.AIRPLANE), asked)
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
