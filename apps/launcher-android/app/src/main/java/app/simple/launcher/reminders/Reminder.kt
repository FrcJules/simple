package app.simple.launcher.reminders

import java.time.Duration
import java.time.LocalDate
import java.time.ZonedDateTime

/**
 * Something the family wants said every day at the same time ("Médicaments du matin", "Arroser les plantes"). [minute]: of the day.
 * [doneDay]: the last day (epoch day) it was answered "C'est fait"; [sinceMs]: when it was written, so that it never starts late.
 */
data class Reminder(val id: String, val label: String, val minute: Int, val sinceMs: Long, val doneDay: Long = Long.MIN_VALUE) {
    val time: String get() = "%02d:%02d".format(java.util.Locale.ROOT, minute / 60, minute % 60)

    /** May say something about health: never in a log. */
    override fun toString() = "Reminder(id=$id)"
}

/** One day's reminder, on the home screen now. [ringing]: in its first hour, when it comes before anything else. */
data class DueReminder(val reminder: Reminder, val day: Long, val noted: Boolean = false, val ringing: Boolean = true)

/** When a reminder is shown and when it rings (ADR 0012). Pure, so that midnight, late phones and clock changes are tested. */
object ReminderTimes {
    /** Afterwards it is no longer shown: "Médicaments du matin" in the evening could make someone take them at the wrong time. */
    val SHOWN: Duration = Duration.ofHours(3)

    /** It rings again until it is answered, for one hour. */
    private val RINGS: Duration = Duration.ofHours(1)
    private const val EVERY_MINUTES = 15L

    private fun on(r: Reminder, day: LocalDate, now: ZonedDateTime): ZonedDateTime = day.atTime(r.minute / 60, r.minute % 60).atZone(now.zone)

    /** The latest time it was planned for, today or (just after midnight) yesterday. */
    private fun latest(r: Reminder, now: ZonedDateTime): ZonedDateTime {
        val today = on(r, now.toLocalDate(), now)
        return if (today.isAfter(now)) on(r, now.toLocalDate().minusDays(1), now) else today
    }

    fun due(r: Reminder, now: ZonedDateTime): DueReminder? {
        val at = latest(r, now)
        val day = at.toLocalDate().toEpochDay()
        // Written while the phone's clock was wrong, a day or a moment in the future means nothing: a reminder must not stay silent for years.
        val done = r.doneDay in day..now.toLocalDate().toEpochDay()
        val planned = at.toInstant().toEpochMilli() >= r.sinceMs || r.sinceMs > now.toInstant().toEpochMilli()
        val current = Duration.between(at, now) < SHOWN && planned && !done
        return if (current) DueReminder(r, day, ringing = Duration.between(at, now) < RINGS.plusMinutes(EVERY_MINUTES)) else null
    }

    /** Those to show now: the ringing ones first, then the one waiting for longest. */
    fun due(all: List<Reminder>, now: ZonedDateTime): List<DueReminder> = all.mapNotNull { due(it, now) }.sortedWith(compareByDescending<DueReminder> { it.ringing }.thenBy { latest(it.reminder, now) })

    /** How long it stays shown: its notification goes away by itself at the same moment as on the home screen. */
    fun left(d: DueReminder, now: ZonedDateTime): Duration = SHOWN - Duration.between(latest(d.reminder, now), now)

    /**
     * The ring to make now, or null; [lastRung]: the one already made for this reminder. Android wakes us up a little late, sometimes
     * several minutes: each planned ring is made once, whenever we get to run, unless the next one is close. A phone that was off
     * the whole time still rings once for what it shows.
     */
    fun ringNow(d: DueReminder, lastRung: ZonedDateTime?, now: ZonedDateTime): ZonedDateTime? {
        val first = latest(d.reminder, now)
        val count = (Duration.between(first, now).toMinutes() / EVERY_MINUTES).coerceAtMost(RINGS.toMinutes() / EVERY_MINUTES)
        val slot = first.plusMinutes(count * EVERY_MINUTES)
        val known = lastRung?.takeUnless { it.isAfter(now) } // rung while the clock was wrong
        return when {
            known != null && !known.isBefore(slot) -> null
            known != null && !known.isBefore(first) && Duration.between(slot, now).toMinutes() >= EVERY_MINUTES -> null
            else -> slot
        }
    }

    /** The next moment to wake up for: a repetition of what is due, or the next planned time. Fixed times, whatever happens meanwhile. */
    fun next(all: List<Reminder>, now: ZonedDateTime): ZonedDateTime? = all.flatMap { r ->
        val today = on(r, now.toLocalDate(), now)
        val planned = if (today.isAfter(now)) today else on(r, now.toLocalDate().plusDays(1), now)
        val again = due(r, now)?.let {
            val at = latest(r, now)
            generateSequence(at) { t -> t.plusMinutes(EVERY_MINUTES) }.takeWhile { t -> Duration.between(at, t) <= RINGS }.firstOrNull { t -> t.isAfter(now) }
        }
        listOfNotNull(planned, again)
    }.minOrNull()
}
