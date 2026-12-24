package app.simple.launcher.ui

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.createComposeRule
import app.simple.launcher.Contact
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** "J'appelle Marie…" is said to the end before the phone starts ringing. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class CallingScreenTest {
    @get:Rule val rule = createComposeRule()
    private var speaking by mutableStateOf(false)
    private var launched = false

    private fun show() {
        rule.mainClock.autoAdvance = false
        rule.setContent { CallingScreen(Contact(1, "Marie", "0600000001", null), onCancel = {}, speaking = speaking, onLaunch = { launched = true }) }
    }

    @Test
    fun theCallWaitsForTheEndOfTheSentence() {
        speaking = true
        show()
        rule.mainClock.advanceTimeBy(6_000)
        assertFalse(launched)
        rule.runOnUiThread { speaking = false; Snapshot.sendApplyNotifications() } // the test clock stands still: nothing else tells the screen
        rule.mainClock.advanceTimeByFrame()
        rule.waitForIdle()
        rule.mainClock.advanceTimeBy(2_000)
        assertTrue(launched)
    }

    @Test
    fun aVoiceThatNeverEndsDoesNotPreventTheCall() {
        speaking = true
        show()
        rule.mainClock.advanceTimeBy(13_000)
        assertTrue(launched)
    }

    @Test
    fun withoutAVoiceTheCallStartsAfterThreeSeconds() {
        show()
        rule.mainClock.advanceTimeBy(2_500)
        assertFalse(launched)
        rule.mainClock.advanceTimeBy(1_000)
        assertTrue(launched)
    }
}
