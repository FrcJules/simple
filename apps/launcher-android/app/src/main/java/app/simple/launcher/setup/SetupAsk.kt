package app.simple.launcher.setup

import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import app.simple.launcher.HomeRole
import app.simple.launcher.notifications.SimpleNotificationListener
import app.simple.launcher.sms.SmsRole

/**
 * Asks Android for one [SetupStep], or for all that is missing one after the other. After a few refusals Android answers "no" by itself
 * without showing anything: a button would then do nothing at all. An answer that comes faster than anybody can read is taken for that,
 * and Android's own settings page is opened instead.
 *
 * Create it with the activity (it registers for results). [leaving] is called before each screen of Android; [answered] after it.
 */
class SetupAsk(private val activity: ComponentActivity, private val leaving: () -> Unit = {}, private val answered: (SetupStep, Boolean) -> Unit) {
    private var asked: SetupStep? = null
    private var askedAt = 0L
    private var chain = false
    private var answeredAt = Long.MIN_VALUE / 2
    private var goesOn = false
    private var refused by mutableStateOf(emptySet<SetupStep>())

    /** A question or a page of Android is open, or was left without an answer. */
    val waiting: Boolean get() = asked != null

    /**
     * The guide is taken over by another copy of the screen: should that one ask the next question by itself? Yes when the open question
     * was answered meanwhile, or was put behind the new screen before anybody could read it; no when the person left it.
     */
    private val goesOnElsewhere: Boolean
        get() = chain && asked?.let { it.isDone(activity) || SystemClock.elapsedRealtime() - askedAt < NOBODY_READS_THAT_FAST_MS } == true

    /** A question is open, or was answered so recently that a new home screen opening now is the consequence of it. */
    val inUse: Boolean get() = waiting || SystemClock.elapsedRealtime() - answeredAt < JUST_ANSWERED_MS

    /** Goes on where the hidden copy of the screen stopped, with its refusals; [goOn] then asks the next question, if there is one to ask. */
    fun takeOver(other: SetupAsk) {
        refused = other.refused
        goesOn = other.goesOnElsewhere
    }

    /** After [takeOver], once the screen is in front. */
    fun goOn() {
        if (!goesOn) return
        goesOn = false
        val following = next(SetupStep.states(activity))
        if (following != SetupStep.ACCESS && following !in refused) askNext()
    }

    /** What "Continuer" will ask for: the explanation on screen must be about the same thing. */
    fun next(states: Map<SetupStep, Boolean>): SetupStep? = SetupStep.next(states, refused)

    private val question = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { onAnswer(askedNow = true) }
    private val permissions = activity.registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onAnswer(askedNow = true) }
    private val settings = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { onAnswer(askedNow = false) }

    /** "Continuer": the next missing thing, then the following ones for as long as the answer is yes. */
    fun askNext() {
        next(SetupStep.states(activity))?.let { ask(it, thenNext = true) }
    }

    fun ask(step: SetupStep, thenNext: Boolean = false) {
        // A second tap while Android's question is on its way: it would be answered "no" at once, and taken for a refusal.
        if (waiting && SystemClock.elapsedRealtime() - askedAt < NOBODY_READS_THAT_FAST_MS) return
        asked = step
        chain = thenNext
        askedAt = SystemClock.elapsedRealtime()
        leaving()
        when (step) {
            SetupStep.HOME -> start(HomeRole.requestIntent(activity))
            SetupStep.SMS -> start(SmsRole.requestIntent(activity))
            SetupStep.PEOPLE -> permissions.launch(SetupStep.peoplePermissions.toTypedArray())
            SetupStep.ACCESS -> openSettings(step)
        }
    }

    private fun start(intent: Intent?) {
        try {
            if (intent != null) question.launch(intent) else finish(false)
        } catch (e: ActivityNotFoundException) {
            finish(false)
        }
    }

    private fun onAnswer(askedNow: Boolean) {
        val step = asked ?: return // the app was closed meanwhile: the screens read the state again by themselves
        val done = step.isDone(activity)
        if (!done && askedNow && SystemClock.elapsedRealtime() - askedAt < NOBODY_READS_THAT_FAST_MS) openSettings(step) else finish(done)
    }

    private fun finish(done: Boolean) {
        val step = asked ?: return
        asked = null
        answeredAt = SystemClock.elapsedRealtime()
        refused = if (done) refused - step else refused + step
        answered(step, done)
        // The notification access is a page of settings, not a question: its explanation is read first, then "Continuer" is touched again.
        val following = next(SetupStep.states(activity))
        if (chain && done && following != SetupStep.ACCESS && following !in refused) askNext()
    }

    private fun openSettings(step: SetupStep) {
        leaving()
        val app = Uri.fromParts("package", activity.packageName, null)
        val pages = when (step) {
            SetupStep.HOME -> listOf(Intent(Settings.ACTION_HOME_SETTINGS))
            SetupStep.SMS -> listOf(Intent(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS))
            SetupStep.PEOPLE -> listOf(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app))
            SetupStep.ACCESS -> listOfNotNull(
                // Straight to Simple's own switch where Android has that page; otherwise the list of apps.
                if (Build.VERSION.SDK_INT >= 30) {
                    Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                        .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, ComponentName(activity, SimpleNotificationListener::class.java).flattenToString())
                } else null,
                Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS),
            )
        }
        for (page in pages) {
            try {
                settings.launch(page)
                return
            } catch (e: ActivityNotFoundException) {
                continue
            } catch (e: SecurityException) {
                continue // a phone that keeps this page to itself
            }
        }
        finish(false)
    }

    private companion object {
        const val NOBODY_READS_THAT_FAST_MS = 1_000L
        const val JUST_ANSWERED_MS = 3_000L
    }
}
