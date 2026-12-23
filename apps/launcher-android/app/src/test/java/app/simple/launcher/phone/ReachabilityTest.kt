package app.simple.launcher.phone

import android.app.Application
import android.app.NotificationManager
import android.media.AudioManager
import android.provider.Settings
import androidx.test.core.app.ApplicationProvider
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
        assertEquals(Unreachable.MUTED, Reachability.of(fine.copy(ringerMode = AudioManager.RINGER_MODE_SILENT), noon))
        assertEquals(Unreachable.MUTED, Reachability.of(fine.copy(ringerMode = AudioManager.RINGER_MODE_VIBRATE), noon))
        assertEquals(Unreachable.MUTED, Reachability.of(fine.copy(ringVolume = 0), noon))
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
        assertNull(Reachability.of(silence, night))
        assertEquals(Unreachable.MUTED, Reachability.of(silence, noon))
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
