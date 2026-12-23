package app.simple.launcher.messages

import android.content.Context
import android.media.AudioManager
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.Locale

/**
 * Reads a message aloud, only on explicit request. The engine starts asynchronously: a request made before it is
 * ready is queued instead of being reported as a failure. Voice data of the phone's language may be missing on some phones.
 * [speaking] tells the screen when "Écouter" becomes "Arrêter", from the request to the last word.
 */
class Speaker(private val context: Context, private val speaking: MutableStateFlow<Boolean> = MutableStateFlow(false)) : TextToSpeech.OnInitListener {
    private enum class State { STARTING, READY, FAILED }

    private val tts = TextToSpeech(context.applicationContext, this)
    private var state = State.STARTING
    private var pending: String? = null
    private var onUnavailable: (() -> Unit)? = null

    /** The request being read. The end of an earlier one, told late by the engine, must not look like the end of this one. */
    @Volatile private var current = 0

    init {
        tts.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
            override fun onStart(id: String?) = Unit
            override fun onDone(id: String?) = ended(id)
            override fun onStop(id: String?, interrupted: Boolean) = ended(id)
            @Deprecated("Deprecated in Java") override fun onError(id: String?) = ended(id)
            override fun onError(id: String?, errorCode: Int) = ended(id)
        })
    }

    private fun ended(id: String?) {
        if (id == current.toString()) speaking.value = false
    }

    override fun onInit(status: Int) {
        val result = if (status == TextToSpeech.SUCCESS) tts.setLanguage(Locale.getDefault()) else TextToSpeech.ERROR
        state = if (result == TextToSpeech.LANG_MISSING_DATA || result == TextToSpeech.LANG_NOT_SUPPORTED || result == TextToSpeech.ERROR) State.FAILED else State.READY
        val text = pending
        val failure = onUnavailable
        pending = null
        onUnavailable = null
        if (text != null) if (state == State.READY) say(text) else {
            speaking.value = false
            failure?.invoke()
        }
    }

    fun speak(text: String, onUnavailable: () -> Unit) {
        when (state) {
            State.READY -> say(text)
            State.STARTING -> {
                pending = text
                speaking.value = true
                this.onUnavailable = onUnavailable
            }
            State.FAILED -> onUnavailable()
        }
    }

    private fun say(text: String) {
        current++
        speaking.value = true // before: a very short text may end before speak() returns
        if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, current.toString()) != TextToSpeech.SUCCESS) speaking.value = false
    }

    /** Somebody asked to listen: with the sound of voices and music at zero, nothing at all would happen. Left alone otherwise. */
    fun ensureAudible() {
        val audio = context.getSystemService(AudioManager::class.java) ?: return
        if (audio.isVolumeFixed || audio.getStreamVolume(AudioManager.STREAM_MUSIC) > 0) return
        runCatching { audio.setStreamVolume(AudioManager.STREAM_MUSIC, (audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC) / 2).coerceAtLeast(1), 0) }
    }

    fun stop() {
        pending = null // asked for before the engine was ready: not wanted any more
        onUnavailable = null
        current++
        speaking.value = false
        tts.stop()
    }

    fun shutdown() {
        tts.shutdown()
    }
}
