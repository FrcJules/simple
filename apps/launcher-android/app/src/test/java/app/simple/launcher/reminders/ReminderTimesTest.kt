package app.simple.launcher.reminders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.ZoneId
import java.time.ZonedDateTime

class ReminderTimesTest {
    private val paris = ZoneId.of("Europe/Paris")
    private fun at(day: Int, h: Int, m: Int = 0) = ZonedDateTime.of(2027, 1, day, h, m, 0, 0, paris)
    private val morning = Reminder("a", "Médicaments du matin", 8 * 60, sinceMs = 0)

    @Test
    fun shownFromItsTimeForThreeHours() {
        assertNull(ReminderTimes.due(morning, at(5, 7, 59)))
        assertNotNull(ReminderTimes.due(morning, at(5, 8)))
        assertNotNull(ReminderTimes.due(morning, at(5, 10, 59)))
        assertNull(ReminderTimes.due(morning, at(5, 11)))
    }

    @Test
    fun onceDoneItComesBackTheNextDay() {
        val due = ReminderTimes.due(morning, at(5, 8, 5))!!
        val done = morning.copy(doneDay = due.day)
        assertNull(ReminderTimes.due(done, at(5, 8, 30)))
        assertNotNull(ReminderTimes.due(done, at(6, 8)))
    }

    /** The clock was years ahead when it was written or answered, then set right. */
    @Test
    fun aWrongClockDoesNotSilenceItForYears() {
        val future = at(5, 8).plusYears(3)
        assertNotNull(ReminderTimes.due(morning.copy(doneDay = future.toLocalDate().toEpochDay()), at(5, 8, 1)))
        assertNotNull(ReminderTimes.due(morning.copy(sinceMs = future.toInstant().toEpochMilli()), at(5, 8, 1)))
    }

    /** Written at 9 for 8 o'clock: it starts tomorrow, it does not ring for a time already past. */
    @Test
    fun aNewReminderNeverStartsLate() {
        val new = morning.copy(sinceMs = at(5, 9).toInstant().toEpochMilli())
        assertNull(ReminderTimes.due(new, at(5, 9, 1)))
        assertNotNull(ReminderTimes.due(new, at(6, 8, 1)))
    }

    @Test
    fun aLateReminderGoesOnAfterMidnightAndBelongsToItsDay() {
        val late = Reminder("b", "Volets", 23 * 60, sinceMs = 0)
        val due = ReminderTimes.due(late, at(6, 0, 30))!!
        assertEquals(at(5, 23).toLocalDate().toEpochDay(), due.day)
        assertNull(ReminderTimes.due(late.copy(doneDay = due.day), at(6, 0, 31)))
        assertNotNull(ReminderTimes.due(late.copy(doneDay = due.day), at(6, 23)))
    }

    @Test
    fun itRingsEveryQuarterOfAnHourForAnHourThenWaitsForTomorrow() {
        val all = listOf(morning)
        assertEquals(at(5, 8), ReminderTimes.next(all, at(5, 6)))
        assertEquals(at(5, 8, 15), ReminderTimes.next(all, at(5, 8)))
        assertEquals(at(5, 8, 15), ReminderTimes.next(all, at(5, 8, 9))) // opening the phone meanwhile does not push it back
        assertEquals(at(5, 9), ReminderTimes.next(all, at(5, 8, 45)))
        assertEquals(at(6, 8), ReminderTimes.next(all, at(5, 9)))
        assertEquals(at(6, 8), ReminderTimes.next(listOf(morning.copy(doneDay = at(5, 8).toLocalDate().toEpochDay())), at(5, 8, 5)))
        assertNull(ReminderTimes.next(emptyList(), at(5, 8)))
    }

    @Test
    fun theRingingOneThenTheOneWaitingForLongestIsShownFirst() {
        val second = Reminder("c", "Arroser", 9 * 60, sinceMs = 0)
        fun shown(now: ZonedDateTime) = ReminderTimes.due(listOf(second, morning), now).map { it.reminder.id }
        assertEquals(listOf("a", "c"), shown(at(5, 9, 5)))
        assertEquals(listOf("c", "a"), shown(at(5, 9, 30))) // the first one no longer rings: the ringing one must be there to stop it
    }

    private fun ring(now: ZonedDateTime, last: ZonedDateTime?) = ReminderTimes.ringNow(ReminderTimes.due(morning, now)!!, last, now)

    /** Android always wakes us up a little after the time that was asked. */
    @Test
    fun everyPlannedRingIsMadeOnceEvenLate() {
        assertEquals(at(5, 8), ring(at(5, 8).plusNanos(30_000_000), last = at(4, 9)))
        assertNull(ring(at(5, 8, 5), last = at(5, 8))) // woken up by another reminder
        assertEquals(at(5, 8), ring(at(5, 8, 4), last = null)) // the alarm was four minutes late
        assertEquals(at(5, 9), ring(at(5, 9).plusSeconds(2), last = at(5, 8, 45))) // the last one rings too
        assertNull(ring(at(5, 9, 30), last = at(5, 9)))
    }

    /** What rings is what the home screen shows first: both end together. */
    @Test
    fun nothingRingsOnceTheReminderIsQuiet() {
        for (now in listOf(at(5, 8), at(5, 9, 14), at(5, 9, 15), at(5, 10))) {
            assertEquals(now.toString(), ReminderTimes.due(morning, now)!!.ringing, ring(now, last = null) != null)
        }
        assertNull(ring(at(5, 10), last = at(4, 9))) // switched on two hours late
        assertNotNull(ring(at(5, 8, 1), last = at(5, 8).plusYears(2))) // rung with a wrong clock
    }

    /** 28 March 2027: 2:30 does not exist. The reminder is said once, just after. */
    @Test
    fun theHourThatDisappearsInSpringLosesNothing() {
        val night = Reminder("d", "Nuit", 2 * 60 + 30, sinceMs = 0)
        assertNotNull(ReminderTimes.due(night, ZonedDateTime.of(2027, 3, 28, 3, 45, 0, 0, paris)))
    }

    /** The next quarter of an hour is asked for at once; the next day still in stages. */
    @Test
    fun aRepetitionCostsASingleWakeUp() {
        assertEquals(at(5, 8, 15), ReminderTimes.wake(at(5, 8, 15), at(5, 8), repeating = true))
        assertTrue(ReminderTimes.wake(at(6, 8), at(5, 9), repeating = true).isBefore(at(6, 8)))
    }

    /** Android's rule for an alarm that is not exact: late by up to three quarters of the wait, one hour at most. */
    private fun latest(from: ZonedDateTime, asked: ZonedDateTime): ZonedDateTime =
        asked + minOf(Duration.between(from, asked).multipliedBy(3).dividedBy(4), Duration.ofHours(1))

    @Test
    fun howeverLateAndroidIsItRingsWithinAFewMinutes() {
        val target = ZonedDateTime.of(2027, 1, 5, 8, 0, 0, 0, ZoneId.of("Europe/Paris"))
        for (wait in listOf(1L, 8, 9, 14, 15, 60, 80, 140, 600, 1_440, 4_320)) for (late in listOf(false, true)) {
            var now = target.minusMinutes(wait)
            var wakes = 0
            while (now.isBefore(target)) {
                val asked = ReminderTimes.wake(target, now)
                assertTrue(asked.isAfter(now) && !asked.isAfter(target))
                val woken = if (late) latest(now, asked) else asked
                if (asked != target) assertTrue("$wait min: woken after the time", woken.isBefore(target))
                now = woken
                wakes++
            }
            assertTrue("$wait min: ${Duration.between(target, now)}", Duration.between(target, now) <= Duration.ofMinutes(6))
            assertTrue("$wait min: $wakes wake-ups", wakes <= 8)
        }
    }
}
