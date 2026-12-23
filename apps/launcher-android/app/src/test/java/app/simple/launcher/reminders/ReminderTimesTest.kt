package app.simple.launcher.reminders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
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
    fun theOneWaitingForLongestIsShownFirstAndStopsRingingAfterAnHour() {
        val second = Reminder("c", "Arroser", 9 * 60, sinceMs = 0)
        val due = ReminderTimes.due(listOf(second, morning), at(5, 9, 30))
        assertEquals(listOf("a", "c"), due.map { it.reminder.id })
        assertFalse(ReminderTimes.rings(due[0], at(5, 9, 30)))
        assertTrue(ReminderTimes.rings(due[1], at(5, 9, 30)))
    }

    /** 28 March 2027: 2:30 does not exist. The reminder is said once, just after. */
    @Test
    fun theHourThatDisappearsInSpringLosesNothing() {
        val night = Reminder("d", "Nuit", 2 * 60 + 30, sinceMs = 0)
        assertNotNull(ReminderTimes.due(night, ZonedDateTime.of(2027, 3, 28, 3, 45, 0, 0, paris)))
    }
}
