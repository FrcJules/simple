package app.simple.launcher.setup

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
    private val refused = mutableSetOf<SetupStep>()

    private val question = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { onAnswer(askedNow = true) }
    private val permissions = activity.registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onAnswer(askedNow = true) }
    private val settings = activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { onAnswer(askedNow = false) }

    /** "Continuer": the next missing thing, then the following ones for as long as the answer is yes. */
    fun askNext() {
        val states = SetupStep.states(activity)
        if (states.none { (step, done) -> !done && step !in refused }) refused.clear()
        SetupStep.next(states, refused)?.let { ask(it, thenNext = true) }
    }

    fun ask(step: SetupStep, thenNext: Boolean = false) {
        asked = step
        chain = thenNext
        askedAt = SystemClock.elapsedRealtime()
        leaving()
        when (step) {
            SetupStep.HOME -> start(HomeRole.requestIntent(activity))
            SetupStep.SMS -> start(SmsRole.requestIntent(activity))
            SetupStep.PEOPLE -> permissions.launch(SetupStep.PEOPLE_PERMISSIONS)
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
        if (done) refused -= step else refused += step
        answered(step, done)
        // The notification access is a page of settings, not a question: its explanation is read first, then "Continuer" is touched again.
        val next = SetupStep.next(SetupStep.states(activity), refused)
        if (chain && done && next != SetupStep.ACCESS && next !in refused) askNext()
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
    }
}
