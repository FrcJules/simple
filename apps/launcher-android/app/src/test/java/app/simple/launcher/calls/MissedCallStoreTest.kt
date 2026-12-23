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
        s.markSeen("Marie")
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
        s.markSeen("Marie")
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
        assertTrue(store().names().isEmpty())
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
    }

    @Test
    fun anUnreadableFileIsAnEmptyList() {
        prefs.edit().putString("calls", "{broken").commit()
        assertTrue(store().names().isEmpty())
    }

    @Test
    fun theCallerIsKeptOutOfLogs() = assertFalse(MissedCall("Marie", now).toString().contains("Marie"))
}
