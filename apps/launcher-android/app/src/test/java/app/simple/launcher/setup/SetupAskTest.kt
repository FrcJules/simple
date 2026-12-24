package app.simple.launcher.setup

import org.junit.Assert.assertTrue
import org.junit.Assert.assertFalse
import android.app.Activity
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.ComponentActivity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [28]) // before roles: Android's question about the SMS app is a plain screen, and this simulated phone has another SMS app
class SetupAskTest {
    private val answers = mutableListOf<Pair<SetupStep, Boolean>>()
    private val controller = Robolectric.buildActivity(ComponentActivity::class.java)
    private val activity: ComponentActivity = controller.get()
    private val ask = SetupAsk(activity) { step, done -> answers += step to done }.also { controller.setup() }

    private fun refuseAfter(ms: Long) {
        val question = shadowOf(activity).nextStartedActivityForResult
        SystemClock.sleep(ms) // the simulated clock
        shadowOf(activity).receiveResult(question.intent, Activity.RESULT_CANCELED, null)
    }

    /** After a few refusals Android says no by itself, without showing anything: the button must still do something. */
    @Test
    fun aRefusalNobodyHadTimeToGiveOpensAndroidsSettings() {
        ask.ask(SetupStep.SMS)
        refuseAfter(100)
        assertEquals(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS, shadowOf(activity).peekNextStartedActivityForResult().intent.action)
        assertEquals(emptyList<Any>(), answers)
        refuseAfter(100) // back from the settings with nothing changed: that is the answer
        assertEquals(listOf(SetupStep.SMS to false), answers)
        assertNull(shadowOf(activity).nextStartedActivityForResult)
    }

    @Test
    fun aRefusalByThePersonIsRespectedAndTheOthersGoFirst() {
        ask.ask(SetupStep.SMS)
        refuseAfter(5_000)
        assertEquals(listOf(SetupStep.SMS to false), answers)
        assertNull(shadowOf(activity).nextStartedActivityForResult)
        assertEquals(SetupStep.PEOPLE, ask.next(mapOf(SetupStep.SMS to false, SetupStep.PEOPLE to false)))
    }

    /** Android put its new home screen in front of the question: the guide asks again there, unless the person left the question. */
    @Test
    fun aQuestionNobodySawIsAskedAgainElsewhere() {
        assertFalse(ask.goesOnElsewhere)
        ask.ask(SetupStep.SMS, thenNext = true)
        assertTrue(ask.goesOnElsewhere)
        SystemClock.sleep(5_000)
        assertFalse(ask.goesOnElsewhere)
    }

    @Test
    fun aDoubleTapAsksOnce() {
        ask.ask(SetupStep.SMS)
        ask.ask(SetupStep.SMS)
        shadowOf(activity).nextStartedActivityForResult
        assertNull(shadowOf(activity).nextStartedActivityForResult)
    }
}
