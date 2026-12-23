package app.simple.launcher.messages

import android.app.Application
import android.media.AudioManager
import android.os.Looper
import android.speech.tts.TextToSpeech
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowTextToSpeech

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SpeakerTest {
    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val speaking = MutableStateFlow(false)

    @Test
    fun stoppingBeforeTheEngineIsReadyForgetsTheRequest() {
        val speaker = Speaker(app, speaking)
        var failed = false
        speaker.speak("Bonjour") { failed = true }
        assertTrue(speaking.value)
        speaker.stop()
        assertFalse(speaking.value)
        speaker.onInit(TextToSpeech.ERROR) // the engine answers at last: the old request must not come back, not even as a failure
        assertFalse(failed)
        assertFalse(speaking.value)
    }

    @Test
    fun aPhoneWithoutAVoiceSaysSoAndIsNotSpeaking() {
        val speaker = Speaker(app, speaking)
        var failed = false
        speaker.speak("Bonjour") { failed = true }
        speaker.onInit(TextToSpeech.ERROR)
        assertTrue(failed)
        assertFalse(speaking.value)
    }

    /** The engine speaks from its own thread and may tell the end of the first reading after the second one began. */
    @Test
    fun theLateEndOfAnEarlierReadingDoesNotStopThisOne() {
        val speaker = Speaker(app, speaking)
        val engine = shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
        ShadowTextToSpeech.addLanguageAvailability(Locale.getDefault()) // otherwise the simulated phone has no voice at all
        speaker.onInit(TextToSpeech.SUCCESS)
        speaker.speak("Bonjour") {}
        assertTrue(speaking.value)
        val main = shadowOf(Looper.getMainLooper())
        main.idle() // the simulated engine ends every reading by itself
        assertFalse(speaking.value)
        engine.utteranceProgressListener.onDone("1") // told once more, late, and handled only after the next request
        speaker.speak("Au revoir") {}
        main.runOneTask()
        assertTrue(speaking.value)
        main.idle()
        assertFalse(speaking.value)
    }

    @Test
    fun aReadingThatFailsIsSaid() {
        val speaker = Speaker(app, speaking)
        val engine = shadowOf(ShadowTextToSpeech.getLastTextToSpeechInstance())
        ShadowTextToSpeech.addLanguageAvailability(Locale.getDefault()) // otherwise the simulated phone has no voice at all
        speaker.onInit(TextToSpeech.SUCCESS)
        var failed = false
        speaker.speak("Bonjour") { failed = true }
        assertTrue(speaking.value)
        engine.utteranceProgressListener.onError("1", TextToSpeech.ERROR)
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue(failed)
        assertFalse(speaking.value)
    }

    @Test
    fun listeningIsHeardEvenIfTheVolumeWasAtZeroAndLeavesAChosenVolumeAlone() {
        val audio = app.getSystemService(AudioManager::class.java)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, 0, 0)
        val speaker = Speaker(app, speaking)
        speaker.ensureAudible()
        assertTrue(audio.getStreamVolume(AudioManager.STREAM_MUSIC) > 0)
        audio.setStreamVolume(AudioManager.STREAM_MUSIC, 2, 0)
        speaker.ensureAudible()
        assertEquals(2, audio.getStreamVolume(AudioManager.STREAM_MUSIC))
    }
}
