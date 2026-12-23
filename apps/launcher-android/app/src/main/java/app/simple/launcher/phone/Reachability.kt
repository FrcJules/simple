package app.simple.launcher.phone

import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import java.time.LocalTime
import kotlinx.coroutines.delay

/** Why the family's calls would not reach the person holding the phone, although nothing looks wrong (ADR 0010). */
enum class Unreachable { AIRPLANE, MUTED }

/** What the phone says about itself; read with public system settings, no permission. */
data class PhoneSound(val airplane: Boolean, val ringerMode: Int, val ringVolume: Int, val interruptions: Int, val fixedVolume: Boolean = false)

object Reachability {
    /**
     * "Ne pas déranger" is often wanted: a family lets only its own calls through, or silences the night. It is told apart as far as
     * the phone allows: with exceptions, never a warning; total silence, only in the daytime.
     */
    fun of(p: PhoneSound, time: LocalTime): Unreachable? = when {
        p.airplane -> Unreachable.AIRPLANE
        p.fixedVolume -> null // a device without a volume of its own
        p.interruptions == NotificationManager.INTERRUPTION_FILTER_PRIORITY -> null
        p.interruptions == NotificationManager.INTERRUPTION_FILTER_NONE || p.interruptions == NotificationManager.INTERRUPTION_FILTER_ALARMS ->
            if (time in MORNING..EVENING) Unreachable.MUTED else null
        // Vibrating counts as muted: a phone on a table or in another room is not heard.
        p.ringerMode != AudioManager.RINGER_MODE_NORMAL || p.ringVolume == 0 -> Unreachable.MUTED
        else -> null
    }

    fun read(c: Context): PhoneSound {
        val audio = c.getSystemService(AudioManager::class.java)
        val notifications = c.getSystemService(NotificationManager::class.java)
        return PhoneSound(
            airplane = Settings.Global.getInt(c.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0,
            ringerMode = audio?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL,
            ringVolume = audio?.getStreamVolume(AudioManager.STREAM_RING) ?: 1,
            interruptions = notifications?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_UNKNOWN,
            fixedVolume = audio?.isVolumeFixed ?: true,
        )
    }

    /** One touch puts the ringtone back where Android lets an app do it; otherwise its own settings open at the right place. */
    fun repair(c: Context, problem: Unreachable) {
        if (problem == Unreachable.AIRPLANE) return open(c, Settings.ACTION_AIRPLANE_MODE_SETTINGS) // no app may switch it off itself
        try {
            c.getSystemService(AudioManager::class.java)?.let { audio ->
                if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
                val loud = (audio.getStreamMaxVolume(AudioManager.STREAM_RING) * LOUD).toInt().coerceAtLeast(1)
                // FLAG_PLAY_SOUND: the ringtone's volume is heard at once, the proof that it worked.
                if (audio.getStreamVolume(AudioManager.STREAM_RING) < loud) audio.setStreamVolume(AudioManager.STREAM_RING, loud, AudioManager.FLAG_PLAY_SOUND)
            }
        } catch (e: SecurityException) {
            // Leaving full silence touches "Ne pas déranger", which Android keeps for itself.
        }
        if (of(read(c), LocalTime.NOON) == Unreachable.MUTED) open(c, Settings.ACTION_SOUND_SETTINGS)
    }

    private fun open(c: Context, action: String) {
        for (a in listOf(action, Settings.ACTION_SETTINGS)) {
            try {
                return c.startActivity(Intent(a).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: ActivityNotFoundException) {
                continue
            }
        }
    }

    private val MORNING: LocalTime = LocalTime.of(8, 0)
    private val EVENING: LocalTime = LocalTime.of(21, 0)

    /** Loud enough for the next room, short of the maximum. */
    private const val LOUD = 0.8f
}

/** Follows the phone's sound and network switches while the home screen is in view, and never otherwise (see rememberHomeStatus). */
@Composable
fun rememberUnreachable(): Unreachable? {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var problem by remember { mutableStateOf(Reachability.of(Reachability.read(context), LocalTime.now())) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            fun update() {
                problem = Reachability.of(Reachability.read(context), LocalTime.now())
            }
            val receiver = object : BroadcastReceiver() {
                override fun onReceive(c: Context, intent: Intent) = update()
            }
            // Broadcasts only the system may send.
            ContextCompat.registerReceiver(
                context, receiver,
                IntentFilter(Intent.ACTION_AIRPLANE_MODE_CHANGED).apply {
                    addAction(AudioManager.RINGER_MODE_CHANGED_ACTION)
                    addAction(NotificationManager.ACTION_INTERRUPTION_FILTER_CHANGED)
                },
                ContextCompat.RECEIVER_NOT_EXPORTED,
            )
            try {
                while (true) {
                    update()
                    delay(60_000) // the volume alone has no broadcast, and the night begins and ends
                }
            } finally {
                context.unregisterReceiver(receiver)
            }
        }
    }
    return problem
}
