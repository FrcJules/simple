package app.simple.launcher.setup

import org.junit.Assert.assertNotNull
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

    /** Android opens its new home screen in a second copy of ours, in front of the one that was asking. */
    private fun takenOver(): Pair<ComponentActivity, SetupAsk> {
        val second = Robolectric.buildActivity(ComponentActivity::class.java)
        val other = SetupAsk(second.get()) { _, _ -> }
        second.setup()
        // The simulation keeps one list for all screens: what the first copy asked is taken out, so only the second one's questions are left.
        while (shadowOf(activity).nextStartedActivityForResult != null) Unit
        other.takeOver(ask)
        other.goOn()
        return second.get() to other
    }

    @Test
    fun aQuestionNobodySawIsAskedAgainByTheNewScreen() {
        ask.ask(SetupStep.SMS, thenNext = true)
        assertTrue(ask.inUse)
        val (screen, other) = takenOver()
        assertNotNull(shadowOf(screen).nextStartedActivityForResult)
        assertTrue(other.waiting)
    }

    @Test
    fun aQuestionThePersonLeftIsNotAskedAgain() {
        ask.ask(SetupStep.SMS, thenNext = true)
        SystemClock.sleep(5_000)
        assertNull(shadowOf(takenOver().first).nextStartedActivityForResult)
    }

    @Test
    fun aSingleStepDoesNotStartTheOthersOnTheNewScreen() {
        ask.ask(SetupStep.SMS)
        assertNull(shadowOf(takenOver().first).nextStartedActivityForResult)
    }

    @Test
    fun refusalsAreKeptAndAnAnswerStaysFreshForAMoment() {
        assertFalse(ask.inUse)
        ask.ask(SetupStep.SMS)
        refuseAfter(5_000)
        assertTrue(ask.inUse) // the new home screen may be created just after the answer
        val (_, other) = takenOver()
        assertEquals(SetupStep.PEOPLE, other.next(mapOf(SetupStep.SMS to false, SetupStep.PEOPLE to false)))
        SystemClock.sleep(5_000)
        assertFalse(ask.inUse)
    }

    @Test
    fun aDoubleTapAsksOnce() {
        ask.ask(SetupStep.SMS)
        ask.ask(SetupStep.SMS)
        shadowOf(activity).nextStartedActivityForResult
        assertNull(shadowOf(activity).nextStartedActivityForResult)
    }
}
