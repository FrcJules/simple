package app.simple.launcher.ui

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
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "fr-rFR-w411dp-h891dp-xxhdpi")
class HomeMissedCallTest {
    @get:Rule val rule = createComposeRule()
    private val now = 1_800_000_000_000L
    private val marie = Contact(1, "Marie", "0600000001", null)

    /** The banner takes no touch just after it changed. */
    private fun settle() {
        rule.waitForIdle() // the change must be on screen first: the delay starts from there
        rule.mainClock.advanceTimeBy(SETTLE_MS + 100)
        rule.waitForIdle()
    }

    /** A double tap on "C'est vu" must not deal with the next caller too, whom nobody has read yet. */
    @Test
    fun aDoubleTapDoesNotReachTheNextCaller() {
        var shown by mutableStateOf(MissedCallItem(MissedCall("Marie", now), marie))
        val seen = mutableListOf<String>()
        rule.setContent {
            HomeScreen("Jean-Pierre", missedCall = shown, nowMs = now, onMissedCallSeen = { seen += it.call.from; shown = MissedCallItem(MissedCall("Jules", now), null) })
        }
        settle()
        rule.onNodeWithText("C'est vu", useUnmergedTree = true).performClick()
        rule.onNodeWithText("C'est vu", useUnmergedTree = true).performClick()
        assertEquals(listOf("Marie"), seen)
        settle()
        rule.onNodeWithText("C'est vu", useUnmergedTree = true).performClick()
        assertEquals(listOf("Marie", "Jules"), seen)
    }

    @Test
    fun cEstVuCanBeTakenBack() {
        var undone = 0
        rule.setContent { HomeScreen("Jean-Pierre", missedCall = MissedCallItem(MissedCall("Marie", now), marie, noted = true), nowMs = now, onMissedCallUndo = { undone++ }) }
        rule.onNodeWithText("C'est noté", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("Rappeler", useUnmergedTree = true).assertDoesNotExist()
        settle()
        rule.onNodeWithText("Annuler", useUnmergedTree = true).performClick()
        assertEquals(1, undone)
    }

    @Test
    fun aNumberDisguisedAsANameIsUnknownAndOtherCallsAreCounted() {
        rule.setContent { HomeScreen("Jean-Pierre", missedCall = MissedCallItem(MissedCall("Banque 0123456789", now), null, others = 2), nowMs = now) }
        rule.onNodeWithText("Numéro inconnu", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("Banque", substring = true, useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithText("et 2 autres appels", useUnmergedTree = true).assertIsDisplayed()
    }

    @Test
    fun someoneKnownCanBeCalledBack() {
        val asked = mutableListOf<String>()
        rule.setContent {
            HomeScreen("Jean-Pierre", missedCall = MissedCallItem(MissedCall("Marie", now), marie), nowMs = now, onCallBack = { asked += "call" }, onMissedCallSeen = { asked += "seen" })
        }
        rule.onNodeWithText("Marie", useUnmergedTree = true).assertIsDisplayed()
        settle()
        rule.onNodeWithText("Rappeler", useUnmergedTree = true).performClick()
        rule.onNodeWithText("C'est vu", useUnmergedTree = true).performClick()
        assertEquals(listOf("call", "seen"), asked)
    }

    @Test
    fun anUnknownNumberIsNeverOfferedToCallBack() {
        rule.setContent { HomeScreen("Jean-Pierre", missedCall = MissedCallItem(MissedCall("01 23 45 67 89", now), null), nowMs = now) }
        rule.onNodeWithText("Numéro inconnu", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("01 23 45 67 89", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("Rappeler", useUnmergedTree = true).assertDoesNotExist()
    }

    /** On a small phone the call is one card to touch, which opens the two buttons; the tiles keep their names. */
    @Test
    @Config(qualifiers = "fr-rFR-w320dp-h568dp-xhdpi")
    fun onASmallPhoneTheCardOpensTheButtons() {
        var asked = 0
        rule.setContent { HomeScreen("Jean-Pierre", missedCall = MissedCallItem(MissedCall("Marie", now), marie), nowMs = now, onCallBack = { asked++ }) }
        rule.onNodeWithText("Mes photos").assertIsDisplayed()
        rule.onNodeWithText("Rappeler", useUnmergedTree = true).assertDoesNotExist()
        settle()
        rule.onNodeWithText("Marie", useUnmergedTree = true).performClick()
        settle()
        rule.onNodeWithText("Rappeler", useUnmergedTree = true).performClick()
        assertEquals(1, asked)
    }

    @Test
    fun theDayIsSaidInWords() {
        val today = LocalDate.of(2026, 12, 23)
        assertEquals(CallDay.TODAY, callDay(today, today))
        assertEquals(CallDay.YESTERDAY, callDay(today.minusDays(1), today))
        assertEquals(CallDay.EARLIER, callDay(today.minusDays(2), today))
    }
}
