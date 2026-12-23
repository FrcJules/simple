package app.simple.launcher.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.simple.launcher.phone.Unreachable
import app.simple.launcher.reminders.DueReminder
import app.simple.launcher.reminders.Reminder
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "fr-rFR-w411dp-h891dp-xxhdpi")
class HomeReminderTest {
    @get:Rule val rule = createComposeRule()
    private fun due(id: String, label: String) = DueReminder(Reminder(id, label, 480, 0), 1)

    private fun settle() {
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(SETTLE_MS + 100)
        rule.waitForIdle()
    }

    @Test
    fun aDoubleTapAnswersOneReminderOnly() {
        var shown by mutableStateOf(due("a", "Médicaments du matin"))
        val done = mutableListOf<String>()
        rule.setContent { HomeScreen("Jean-Pierre", unreachable = Unreachable.MUTED, reminder = shown, onReminderDone = { done += it.reminder.id; shown = due("b", "Arroser") }) }
        rule.onNodeWithText("Médicaments du matin", useUnmergedTree = true).assertIsDisplayed()
        settle()
        rule.onNodeWithText("C'est fait", useUnmergedTree = true).performClick()
        rule.onNodeWithText("C'est fait", useUnmergedTree = true).performClick()
        assertEquals(listOf("a"), done)
    }

    /** It rings: "C'est fait" must be there to stop it, even in airplane mode. */
    @Test
    fun itComesBeforeAirplaneMode() {
        rule.setContent { HomeScreen("Jean-Pierre", unreachable = Unreachable.AIRPLANE, reminder = due("a", "Médicaments du matin")) }
        rule.onNodeWithText("C'est fait", useUnmergedTree = true).assertIsDisplayed()
    }

    /** Once it no longer rings, being out of reach matters more. */
    @Test
    fun aQuietReminderWaitsBehindAirplaneMode() {
        rule.setContent { HomeScreen("Jean-Pierre", unreachable = Unreachable.AIRPLANE, reminder = due("a", "Médicaments du matin").copy(ringing = false)) }
        rule.onNodeWithText("Personne ne peut vous appeler", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("C'est fait", useUnmergedTree = true).assertDoesNotExist()
    }

    /** A finger put on the words to read them must not say that the tablets were taken. */
    @Test
    @Config(qualifiers = "fr-rFR-w320dp-h568dp-xhdpi")
    fun onASmallPhoneOnlyTheButtonAnswers() {
        var done = 0
        rule.setContent { HomeScreen("Jean-Pierre", unreachable = Unreachable.MUTED, reminder = due("a", "Médicaments du matin"), onReminderDone = { done++ }) }
        settle()
        rule.onNodeWithText("Le son est coupé", useUnmergedTree = true).assertIsDisplayed()
        rule.onNodeWithText("Médicaments du matin", useUnmergedTree = true).performClick()
        assertEquals(0, done)
        rule.onNodeWithText("C'est fait", useUnmergedTree = true).performClick()
        assertEquals(1, done)
    }

    @Test
    fun itCanBeTakenBack() {
        var undone = 0
        rule.setContent { HomeScreen("Jean-Pierre", reminder = due("a", "Médicaments du matin").copy(noted = true), onReminderUndo = { undone++ }) }
        settle()
        rule.onNodeWithText("Annuler", useUnmergedTree = true).performClick()
        assertEquals(1, undone)
    }
}
