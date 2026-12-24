package app.simple.launcher.calls

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MissedCallStoreTest {
    private var now = 1_800_000_000_000L
    private val minute = 60_000L
    private val prefs = ApplicationProvider.getApplicationContext<Context>().getSharedPreferences("test_missed", Context.MODE_PRIVATE)

    private fun store() = MissedCallStore(prefs) { now }
    private fun MissedCallStore.names() = unseen.value.map { it.from }

    @Test
    fun theMostRecentCallerComesFirstAndSurvivesARestart() {
        store().apply { add("Marie", now - 2 * minute); add("Jules", now - minute) }
        assertEquals(listOf("Jules", "Marie"), store().names())
    }

    @Test
    fun oneCallerIsOneEntryWithTheLatestTime() {
        val s = store()
        s.add("Marie", now - 30 * minute)
        s.add(" marie ", now - minute)
        assertEquals(now - minute, s.unseen.value.single().atMs)
    }

    /** Phone apps post their notifications again after a restart or when another call comes. */
    @Test
    fun aCallAlreadySeenDoesNotComeBack() {
        val s = store()
        s.add("Marie", now - 10 * minute)
        s.markSeen("Marie", now)
        s.add("Marie", now - 10 * minute)
        s.add("Marie", now - 10 * minute + 2_000) // the same call told by the system, a moment later
        assertTrue(s.names().isEmpty())
        store().add("Marie", now - 10 * minute)
        assertTrue(store().names().isEmpty())
    }

    @Test
    fun aNewCallFromSomeoneAlreadySeenIsShown() {
        val s = store()
        s.add("Marie", now - 10 * minute)
        s.markSeen("Marie", now)
        s.add("Marie", now - minute)
        assertEquals(listOf("Marie"), s.names())
    }

    @Test
    fun callsAreForgottenAfterSixDays() {
        val s = store()
        s.add("Marie", now)
        val call = s.unseen.value.single()
        now += MissedCallStore.KEEP_MS
        assertFalse(s.isCurrent(call))
        s.purge() // what every return to the home screen does
        assertEquals("[]", prefs.getString("calls", null))
        assertTrue(s.names().isEmpty())
    }

    /** The app may not run for a week: the file is cleaned when it is read, seen calls included. */
    @Test
    fun expiredCallsAreRemovedFromTheFileWhenItIsOpened() {
        store().apply { add("Marie", now); markSeen("Marie", now) }
        now += MissedCallStore.KEEP_MS
        store()
        assertEquals("[]", prefs.getString("calls", null))
    }

    /** The phone's clock was ahead, then corrected: such a call must neither stay nor hide the next ones. */
    @Test
    fun aCallDatedInTheFutureIsForgotten() {
        store().add("Marie", now)
        now -= 10 * 24 * 60 * minute
        val s = store()
        assertTrue(s.names().isEmpty())
        s.add("Marie", now)
        assertEquals(listOf("Marie"), s.names())
    }

    /** After an empty battery the phone starts at an old date, until the network gives the right one: nothing may be lost meanwhile. */
    @Test
    fun aPhoneWhoseDateIsNotSetYetLosesNothing() {
        store().add("Marie", now)
        val right = now
        now = 1_000_000L
        val s = store()
        s.purge()
        assertFalse(s.isCurrent(s.unseen.value.single()))
        now = right + minute
        assertTrue(s.isCurrent(s.unseen.value.single()))
        assertEquals(listOf("Marie"), store().names())
    }

    @Test
    fun aCallThatCameWhileTheScreenWasReadIsNotMarkedSeen() {
        val s = store()
        val shown = now - 10 * minute
        s.add("Marie", shown)
        s.add("Marie", now)
        s.markSeen("Marie", shown)
        assertEquals(listOf("Marie"), s.names())
    }

    @Test
    fun aCallIsNeverInTheFutureAndTheListIsBounded() {
        val s = store()
        s.add("Marie", now + 60 * minute)
        assertEquals(now, s.unseen.value.single().atMs)
        repeat(50) { now += minute; s.add("06000000$it", now) }
        assertEquals(MissedCallStore.MAX_CALLERS, s.names().size)
    }

    @Test
    fun erasingForgetsEverything() {
        store().apply { add("Marie", now); clear() }
        assertTrue(store().names().isEmpty())
        assertFalse(prefs.contains("calls"))
        store().add("Marie", now) // the phone app posts its notification again
        assertTrue(store().names().isEmpty())
        store().add("Marie", now + minute.also { now += it })
        assertEquals(listOf("Marie"), store().names())
    }

    @Test
    fun anUnreadableFileIsAnEmptyList() {
        prefs.edit().putString("calls", "{broken").commit()
        assertTrue(store().names().isEmpty())
    }

    @Test
    fun theCallerIsKeptOutOfLogs() = assertFalse(MissedCall("Marie", now).toString().contains("Marie"))

    @Test
    fun theHistoryKeepsEveryCallSeenOrNotAndSurvivesARestart() {
        val s = store()
        s.add("Marie", now - 30 * minute)
        s.add("Marie", now - 10 * minute)
        s.markSeen("Marie", now)
        s.add("Marie", now - 10 * minute) // posted again
        s.placed("Jules", "0600000002")
        assertEquals(listOf("Jules", "Marie", "Marie"), store().history.value.map { it.from })
        assertEquals(listOf(true, false, false), store().history.value.map { it.placed })
        assertEquals("0600000002", store().history.value.first().number)
    }

    @Test
    fun theHistoryIsForgottenAfterAMonthAndErasedWithTheRest() {
        val s = store()
        s.placed("Jules", "0600000002")
        now += MissedCallStore.HISTORY_MS
        s.purge()
        assertTrue(s.history.value.isEmpty())
        s.add("Marie", now)
        s.clear()
        assertTrue(store().history.value.isEmpty())
    }

    @Test
    fun theHistoryIsNeverEndless() {
        val s = store()
        repeat(MissedCallStore.MAX_HISTORY + 5) { now += minute; s.placed("Jules", "0600000002") }
        assertEquals(MissedCallStore.MAX_HISTORY, s.history.value.size)
    }

    /** The first start of the version that has a history. */
    @Test
    fun theMissedCallsAlreadyKnownStartTheHistory() {
        store().add("Marie", now - minute)
        prefs.edit().remove("history").commit()
        assertEquals(listOf("Marie"), store().history.value.map { it.from })
    }

    /** At the start, the notification bar may tell the latest call first. */
    @Test
    fun anOlderCallToldLaterIsStillInTheHistory() {
        val s = store()
        s.add("Marie", now - minute)
        s.add("Marie", now - 60 * minute)
        assertEquals(1, s.names().size)
        assertEquals(2, s.history.value.size)
    }
}
