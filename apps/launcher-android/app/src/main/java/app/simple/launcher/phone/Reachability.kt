package app.simple.launcher.phone

import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.Ringtone
import android.media.RingtoneManager
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.annotation.StringRes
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
import app.simple.launcher.R
import java.time.LocalTime
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest

/**
 * Why the family's calls would not reach the person holding the phone, although nothing looks wrong (ADR 0010).
 * [SILENCED]: muted too, but in a way only Android's own settings may undo. [SOUND_BACK]: just repaired, said for a few seconds.
 */
enum class Unreachable { AIRPLANE, MUTED, SILENCED, SOUND_BACK }

/** What the phone says about itself; read with public system settings, no permission. */
data class PhoneSound(val airplane: Boolean, val ringerMode: Int, val ringVolume: Int, val interruptions: Int, val fixedVolume: Boolean = false, val mayLeaveSilence: Boolean = false)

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
            if (time in MORNING..EVENING) Unreachable.SILENCED else null
        // Android ties the silent mode to "Ne pas déranger": an app without access to it may only leave the vibrating mode.
        p.ringerMode == AudioManager.RINGER_MODE_SILENT && !p.mayLeaveSilence -> Unreachable.SILENCED
        // Vibrating counts as muted: a phone on a table or in another room is not heard.
        p.ringerMode != AudioManager.RINGER_MODE_NORMAL || p.ringVolume == 0 -> Unreachable.MUTED
        else -> null
    }

    /** Whether it really rings again. "Ne pas déranger" with exceptions also ends the warning, but gives no sound back: nothing to announce. */
    fun rings(p: PhoneSound): Boolean = !p.airplane && p.ringerMode == AudioManager.RINGER_MODE_NORMAL && p.ringVolume > 0 &&
        (p.interruptions == NotificationManager.INTERRUPTION_FILTER_ALL || p.interruptions == NotificationManager.INTERRUPTION_FILTER_UNKNOWN)

    fun read(c: Context): PhoneSound {
        val audio = c.getSystemService(AudioManager::class.java)
        val notifications = c.getSystemService(NotificationManager::class.java)
        return PhoneSound(
            airplane = Settings.Global.getInt(c.contentResolver, Settings.Global.AIRPLANE_MODE_ON, 0) != 0,
            ringerMode = audio?.ringerMode ?: AudioManager.RINGER_MODE_NORMAL,
            ringVolume = audio?.getStreamVolume(AudioManager.STREAM_RING) ?: 1,
            interruptions = notifications?.currentInterruptionFilter ?: NotificationManager.INTERRUPTION_FILTER_UNKNOWN,
            fixedVolume = audio?.isVolumeFixed ?: true,
            mayLeaveSilence = notifications?.isNotificationPolicyAccessGranted ?: false,
        )
    }

    /** One touch puts the ringtone back where Android lets an app do it; otherwise its own settings open at the right place. */
    fun repair(c: Context, problem: Unreachable) {
        if (problem == Unreachable.AIRPLANE) return open(c, Settings.ACTION_AIRPLANE_MODE_SETTINGS) // no app may switch it off itself
        if (problem == Unreachable.SILENCED) return openSound(c)
        ringLoud(c) { it < LOUD }
        repairs.value++
        if (rings(read(c)) || read(c).fixedVolume) beep(c) else openSound(c)
    }

    private fun openSound(c: Context) {
        askedAt = SystemClock.elapsedRealtime()
        open(c, Settings.ACTION_SOUND_SETTINGS)
    }

    private fun ringLoud(c: Context, tooLow: (Float) -> Boolean) {
        try {
            val audio = c.getSystemService(AudioManager::class.java) ?: return
            if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) audio.ringerMode = AudioManager.RINGER_MODE_NORMAL
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_RING)
            if (tooLow(audio.getStreamVolume(AudioManager.STREAM_RING).toFloat() / max)) {
                audio.setStreamVolume(AudioManager.STREAM_RING, (max * LOUD).toInt().coerceAtLeast(1), 0)
            }
        } catch (e: SecurityException) {
            // Silenced since the screen was drawn: only Android's settings may undo it.
        }
    }

    /** When "Réparer" last opened Android's sound settings. */
    private var askedAt: Long? = null

    /**
     * The sound came back through Android's settings. Some phones (Samsung) then ring at the lowest volume: "Le son est remis" would be
     * said of a phone nobody hears. Only just after "Réparer", and only when it is almost nothing: any other volume may be the family's choice.
     */
    internal fun finishRepair(c: Context) {
        val asked = askedAt ?: return
        askedAt = null
        if (SystemClock.elapsedRealtime() - asked < REPAIR_MS) ringLoud(c) { it < FAINT }
    }

    /** What to touch in Android's settings, in the words written there: Samsung has its own. */
    @StringRes
    fun step(problem: Unreachable, interruptions: Int, samsung: Boolean = SAMSUNG): Int = when {
        problem == Unreachable.AIRPLANE -> if (samsung) R.string.airplane_step_samsung else R.string.airplane_step
        // "Ne pas déranger" is off: the three choices "Son, Vibreur, Muet" are the only cause.
        samsung && interruptions == NotificationManager.INTERRUPTION_FILTER_ALL -> R.string.silent_step_samsung
        else -> R.string.silent_step
    }

    private val SAMSUNG = Build.MANUFACTURER.equals("samsung", ignoreCase = true)

    /** Counts the repairs, so that the banner goes away at once: the volume alone has no broadcast. */
    internal val repairs = MutableStateFlow(0)

    /** Kept: Android stops a sound nobody holds any more. */
    private var proof: Ringtone? = null

    /** One short sound at the ringtone's volume: the proof that it worked. */
    private fun beep(c: Context) {
        runCatching {
            proof?.stop()
            proof = RingtoneManager.getRingtone(c.applicationContext, RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION))?.apply {
                audioAttributes = AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_NOTIFICATION_RINGTONE).build()
                play()
            }
        }
    }

    private fun open(c: Context, action: String) {
        for (a in listOf(action, Settings.ACTION_SETTINGS)) {
            try {
                // Cleared: Android would otherwise bring back the settings where they were left, on another page (seen on a Galaxy S21).
                return c.startActivity(Intent(a).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            } catch (e: ActivityNotFoundException) {
                continue
            }
        }
    }

    private val MORNING: LocalTime = LocalTime.of(8, 0)
    private val EVENING: LocalTime = LocalTime.of(21, 0)

    /** Loud enough for the next room, short of the maximum. */
    private const val LOUD = 0.8f

    /** Hardly heard with the phone in the hand. */
    private const val FAINT = 0.15f
    private const val REPAIR_MS = 10 * 60_000L
}

/** Long enough to read "Le son est remis". */
private const val SAID_MS = 4_000L

/** Follows the phone's sound and network switches while the home screen is in view, and never otherwise (see rememberHomeStatus). */
@Composable
fun rememberUnreachable(): Unreachable? {
    val context = LocalContext.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var problem by remember { mutableStateOf(Reachability.of(Reachability.read(context), LocalTime.now())) }
    LaunchedEffect(lifecycle) {
        var seen = Reachability.repairs.value
        var sayUntil = 0L
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            fun update() {
                val phone = Reachability.read(context)
                val now = Reachability.of(phone, LocalTime.now())
                // Repaired in Android's settings: said too (but not when the evening or "Ne pas déranger" alone made the silence normal).
                if (now == null && (problem == Unreachable.MUTED || problem == Unreachable.SILENCED) && Reachability.rings(phone)) {
                    Reachability.finishRepair(context)
                    Reachability.repairs.value++
                } else problem = now ?: Unreachable.SOUND_BACK.takeIf { SystemClock.elapsedRealtime() < sayUntil }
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
                Reachability.repairs.collectLatest { count ->
                    if (count != seen) {
                        seen = count
                        sayUntil = SystemClock.elapsedRealtime() + SAID_MS
                        problem = null // what it was no longer matters: said once
                        update()
                        delay(SAID_MS)
                    }
                    while (true) {
                        update()
                        val said = sayUntil - SystemClock.elapsedRealtime() // the screen may have been switched off meanwhile
                        delay(if (said > 0) said + 1 else 60_000) // the volume alone has no broadcast, and the night begins and ends
                    }
                }
            } finally {
                context.unregisterReceiver(receiver)
            }
        }
    }
    return problem
}
