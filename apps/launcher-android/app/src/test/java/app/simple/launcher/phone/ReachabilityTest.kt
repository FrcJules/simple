package app.simple.launcher.phone

import android.app.Application
import android.app.NotificationManager
import android.content.Intent
import android.media.AudioManager
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
import app.simple.launcher.R
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.LocalTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ReachabilityTest {
    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val audio get() = app.getSystemService(AudioManager::class.java)
    private val fine = PhoneSound(airplane = false, ringerMode = AudioManager.RINGER_MODE_NORMAL, ringVolume = 5, interruptions = NotificationManager.INTERRUPTION_FILTER_ALL)
    private val noon = LocalTime.NOON
    private val night = LocalTime.of(23, 0)

    @Test
    fun aPhoneThatRingsSaysNothing() = assertNull(Reachability.of(fine, noon))

    @Test
    fun aMutedPhoneIsSaid() {
        assertEquals(Unreachable.MUTED, Reachability.of(fine.copy(ringerMode = AudioManager.RINGER_MODE_VIBRATE), noon))
        assertEquals(Unreachable.MUTED, Reachability.of(fine.copy(ringVolume = 0), noon))
    }

    /** Android lets no ordinary app leave the silent mode: the button must not promise it. */
    @Test
    fun theSilentModeIsUndoneInTheSettings() {
        val silent = fine.copy(ringerMode = AudioManager.RINGER_MODE_SILENT)
        assertEquals(Unreachable.SILENCED, Reachability.of(silent, noon))
        assertEquals(Unreachable.MUTED, Reachability.of(silent.copy(mayLeaveSilence = true), noon))
        Reachability.repair(app, Unreachable.SILENCED)
        val opened = shadowOf(app).nextStartedActivity
        assertEquals(Settings.ACTION_SOUND_SETTINGS, opened.action)
        assertTrue(opened.flags and Intent.FLAG_ACTIVITY_CLEAR_TASK != 0) // not the page where the settings were left
    }

    private val loudness get() = audio.getStreamVolume(AudioManager.STREAM_RING).toFloat() / audio.getStreamMaxVolume(AudioManager.STREAM_RING)

    /** Seen on a Galaxy S21: back from "Muet", the ringtone is at 1 out of 15. */
    @Test
    fun hardlyHeardAfterTheSettingsItIsMadeLouder() {
        audio.setStreamVolume(AudioManager.STREAM_RING, 1, 0)
        Reachability.repair(app, Unreachable.SILENCED)
        Reachability.finishRepair(app)
        assertTrue(loudness > 0.5f)
        // Asked for once: a volume lowered later is somebody's choice.
        audio.setStreamVolume(AudioManager.STREAM_RING, 1, 0)
        Reachability.finishRepair(app)
        assertEquals(1, audio.getStreamVolume(AudioManager.STREAM_RING))
    }

    @Test
    fun aVolumeChosenInTheSettingsIsKept() {
        val half = audio.getStreamMaxVolume(AudioManager.STREAM_RING) / 2
        audio.setStreamVolume(AudioManager.STREAM_RING, half, 0)
        Reachability.repair(app, Unreachable.SILENCED)
        Reachability.finishRepair(app)
        assertEquals(half, audio.getStreamVolume(AudioManager.STREAM_RING))
    }

    @Test
    fun theStepUsesTheWordsOfThePhone() {
        val all = NotificationManager.INTERRUPTION_FILTER_ALL
        assertEquals(R.string.airplane_step, Reachability.step(Unreachable.AIRPLANE, all, samsung = false))
        assertEquals(R.string.airplane_step_samsung, Reachability.step(Unreachable.AIRPLANE, all, samsung = true))
        assertEquals(R.string.silent_step, Reachability.step(Unreachable.SILENCED, all, samsung = false))
        assertEquals(R.string.silent_step_samsung, Reachability.step(Unreachable.SILENCED, all, samsung = true))
        // "Son" would not end a total "Ne pas déranger".
        assertEquals(R.string.silent_step, Reachability.step(Unreachable.SILENCED, NotificationManager.INTERRUPTION_FILTER_NONE, samsung = true))
    }

    @Test
    fun airplaneModeComesBeforeTheSound() =
        assertEquals(Unreachable.AIRPLANE, Reachability.of(fine.copy(airplane = true, ringVolume = 0), night))

    /** Many families silence strangers this way: their own calls ring, so there is nothing to say. */
    @Test
    fun doNotDisturbWithExceptionsIsAChoice() =
        assertNull(Reachability.of(fine.copy(interruptions = NotificationManager.INTERRUPTION_FILTER_PRIORITY, ringerMode = AudioManager.RINGER_MODE_SILENT), noon))

    @Test
    fun totalSilenceIsNormalAtNightOnly() {
        val silence = fine.copy(interruptions = NotificationManager.INTERRUPTION_FILTER_NONE, ringerMode = AudioManager.RINGER_MODE_SILENT)
        for (t in listOf(night, LocalTime.of(7, 59), LocalTime.of(21, 1))) assertNull(Reachability.of(silence, t))
        for (t in listOf(noon, LocalTime.of(8, 0), LocalTime.of(21, 0))) assertEquals(Unreachable.SILENCED, Reachability.of(silence, t))
    }

    @Test
    fun oneTouchPutsTheSoundBack() {
        audio.ringerMode = AudioManager.RINGER_MODE_VIBRATE
        audio.setStreamVolume(AudioManager.STREAM_RING, 0, 0)
        Reachability.repair(app, Unreachable.MUTED)
        assertEquals(AudioManager.RINGER_MODE_NORMAL, audio.ringerMode)
        assertTrue(audio.getStreamVolume(AudioManager.STREAM_RING) > audio.getStreamMaxVolume(AudioManager.STREAM_RING) / 2)
        assertNull(shadowOf(app).nextStartedActivity) // no Android screen when it is not needed
    }

    /** No application may switch airplane mode off: the right setting opens. */
    @Test
    fun airplaneModeOpensItsSetting() {
        Reachability.repair(app, Unreachable.AIRPLANE)
        assertEquals(Settings.ACTION_AIRPLANE_MODE_SETTINGS, shadowOf(app).nextStartedActivity.action)
    }
}
