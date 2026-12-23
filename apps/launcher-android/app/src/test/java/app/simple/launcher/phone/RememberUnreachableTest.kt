package app.simple.launcher.phone

import android.app.Application
import android.app.NotificationManager
import android.media.AudioManager
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/** What the home screen is told while it stays in view, and when it comes back. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class RememberUnreachableTest {
    @get:Rule val rule = createComposeRule()
    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val audio get() = app.getSystemService(AudioManager::class.java)
    private val seen = mutableListOf<Unreachable?>()

    private class Owner : LifecycleOwner {
        val registry = LifecycleRegistry(this)
        override val lifecycle: Lifecycle get() = registry
    }

    private val owner = Owner()

    /** The effects' clock and the phone's own go together. */
    private fun pass(ms: Long) {
        ShadowSystemClock.advanceBy(Duration.ofMillis(ms))
        rule.mainClock.advanceTimeBy(ms)
        rule.waitForIdle()
    }

    private fun state(s: Lifecycle.State) {
        rule.runOnUiThread { owner.registry.currentState = s }
        rule.waitForIdle()
    }

    @Before
    fun mutedPhoneOnTheHomeScreen() {
        audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE
        rule.setContent { CompositionLocalProvider(LocalLifecycleOwner provides owner) { seen += rememberUnreachable() } }
        state(Lifecycle.State.RESUMED)
        assertEquals(Unreachable.MUTED, seen.last())
    }

    private fun soundBack() {
        audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
        audio.setStreamVolume(AudioManager.STREAM_RING, 5, 0)
    }

    @Test
    fun aRepairIsSaidForAFewSeconds() {
        soundBack()
        pass(60_100)
        assertEquals(Unreachable.SOUND_BACK, seen.last())
        pass(4_100)
        assertNull(seen.last())
    }

    /** Seen on a Galaxy S21: "Son" in its settings leaves the ringtone at 1 out of 15. */
    @Test
    fun backFromTheSettingsAFaintRingtoneIsMadeLouder() {
        state(Lifecycle.State.CREATED)
        audio.ringerMode = AudioManager.RINGER_MODE_SILENT
        state(Lifecycle.State.RESUMED)
        pass(100)
        assertEquals(Unreachable.SILENCED, seen.last())
        Reachability.repair(app, Unreachable.SILENCED)
        state(Lifecycle.State.CREATED)
        audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
        audio.setStreamVolume(AudioManager.STREAM_RING, 1, 0)
        state(Lifecycle.State.RESUMED)
        pass(100)
        assertEquals(Unreachable.SOUND_BACK, seen.last())
        assertTrue(audio.getStreamVolume(AudioManager.STREAM_RING) > audio.getStreamMaxVolume(AudioManager.STREAM_RING) / 2)
    }

    /** The warning ends, but the phone still does not ring for everybody: "Le son est remis" would be false. */
    @Test
    fun doNotDisturbIsNotARepair() {
        val notifications = app.getSystemService(NotificationManager::class.java)
        shadowOf(notifications).setNotificationPolicyAccessGranted(true)
        notifications.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        pass(60_100)
        assertNull(seen.last())
        assertFalse(Unreachable.SOUND_BACK in seen)
    }

    @Test
    fun theScreenSwitchedOffMeanwhileDoesNotMakeItLast() {
        soundBack()
        pass(60_100)
        state(Lifecycle.State.CREATED)
        pass(1_000)
        state(Lifecycle.State.RESUMED)
        pass(4_100)
        assertNull(seen.last())
    }
}
