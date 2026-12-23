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
     * several minutes: each planned ring is made once, whenever we get to run before the next one. After the last one nothing rings
     * any more, even on a phone that was off until then: the reminder is only shown.
     */
    fun ringNow(d: DueReminder, lastRung: ZonedDateTime?, now: ZonedDateTime): ZonedDateTime? {
        val first = latest(d.reminder, now)
        val slot = first.plusMinutes(Duration.between(first, now).toMinutes() / EVERY_MINUTES * EVERY_MINUTES)
        val known = lastRung?.takeUnless { it.isAfter(now) } // rung while the clock was wrong
        return slot.takeIf { Duration.between(first, slot) <= RINGS && (known == null || known.isBefore(slot)) }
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

    /**
     * When to ask Android to wake us for [target]. Without the exact-alarm permission it may be late by three quarters of the wait, up to
     * an hour: a reminder planned the day before could ring at 9 instead of 8. So we ask for an earlier moment whose latest answer still
     * comes before [target], then ask again from there, until the wait is short enough for the delay not to matter.
     */
    fun wake(target: ZonedDateTime, now: ZonedDateTime, repeating: Boolean = false): ZonedDateTime {
        val left = Duration.between(now, target)
        // A sleeping phone only grants an app a few wake-ups an hour: they are kept for the rings themselves.
        if (left <= CLOSE || (repeating && left <= Duration.ofMinutes(EVERY_MINUTES))) return target
        // w + min(3/4 w, 1 h) <= left; a few seconds of margin, as the clock runs while we compute.
        val early = maxOf(left.multipliedBy(4).dividedBy(7), left - MAX_LATE) - Duration.ofSeconds(5)
        return now + early
    }

    private val MAX_LATE: Duration = Duration.ofHours(1)

    /** At most six minutes late from here (nine on Android 11 and older, which space out the wake-ups of a sleeping phone). */
    private val CLOSE: Duration = Duration.ofMinutes(8)
}
