package app.simple.launcher.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.simple.launcher.MainActivity
import app.simple.launcher.R
import java.time.Instant
import java.time.ZonedDateTime
import java.util.concurrent.Executors

/** Rings for the reminders. Android is asked for "about this time" (no exact-alarm permission), see [ReminderTimes.wake]: a few minutes late is possible. */
object ReminderAlarms {
    /**
     * Everything that reads or writes the reminders to ring goes through here, one at a time: a ring prepared before "C'est fait"
     * must not come after it.
     */
    private val lock = Any()

    /** [write], then the notifications and the next alarm brought into line with the result. Reads files: not from the main thread. */
    fun change(context: Context, now: ZonedDateTime = ZonedDateTime.now(), write: (ReminderStore) -> Unit) = synchronized(lock) {
        write(ReminderStore.get(context))
        update(context, now)
    }

    /** Rings for what is due and did not ring yet, takes back what is over, and plans the next alarm. Safe to call at any time. */
    fun update(context: Context, now: ZonedDateTime = ZonedDateTime.now()): Unit = synchronized(lock) {
        val all = ReminderStore.get(context).all.value
        val due = ReminderTimes.due(all, now)
        ring(context, due, now)
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val wake = PendingIntent.getBroadcast(
            context, 0, Intent(context, ReminderReceiver::class.java).setAction(ACTION_RING), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        // One wake-up for all of them; none when there is no reminder.
        val next = ReminderTimes.next(all, now)
        if (next == null) alarms.cancel(wake) else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, ReminderTimes.wake(next, now, repeating = due.any { it.ringing }).toInstant().toEpochMilli(), wake)
    }

    private fun ring(context: Context, due: List<DueReminder>, now: ZonedDateTime) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val rung = context.getSharedPreferences(RUNG, Context.MODE_PRIVATE)
        val write = rung.edit()
        val ids = due.map { it.reminder.id }.toSet()
        // Answered, over or removed. An "Annuler" rings again at the next quarter of an hour, not at once.
        rung.all.keys.filter { it !in ids }.forEach {
            manager.cancel(it, NOTIFICATION)
            if (ReminderStore.get(context).all.value.none { r -> r.id == it }) write.remove(it)
        }
        if (allowed(context)) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_HIGH))
            for (d in due) {
                val last = rung.getLong(d.reminder.id, 0).takeIf { it > 0 }?.let { Instant.ofEpochMilli(it).atZone(now.zone) }
                val slot = ReminderTimes.ringNow(d, last, now) ?: continue
                manager.notify(d.reminder.id, NOTIFICATION, notification(context, d.reminder, ReminderTimes.left(d, now).toMillis()))
                write.putLong(d.reminder.id, slot.toInstant().toEpochMilli())
            }
        }
        write.commit()
    }

    private fun allowed(context: Context) =
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    /** Whether a reminder can be heard: notifications allowed, and the "Rappels" kind not switched off in Android's settings. */
    fun canRing(context: Context): Boolean = NotificationManagerCompat.from(context).areNotificationsEnabled() &&
        context.getSystemService(NotificationManager::class.java)?.getNotificationChannel(CHANNEL)?.importance != NotificationManager.IMPORTANCE_NONE

    private fun notification(context: Context, r: Reminder, leftMs: Long): android.app.Notification {
        val open = PendingIntent.getActivity(
            context, 1, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_simple)
            // The words may be about health: a locked screen, a watch or an app that reads notifications only learns that there is a reminder.
            .setContentTitle(context.getString(R.string.reminder_public))
            .setContentText(context.getString(R.string.reminder_planned, r.time))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC) // it says nothing private: readable even where the messages are hidden
            .setLocalOnly(true)
            .setTimeoutAfter(leftMs) // never still there in the evening for the morning
            .setContentIntent(open)
            .build()
    }

    const val ACTION_RING = "app.simple.launcher.RING_REMINDER"
    const val CHANNEL = "reminders"
    private const val NOTIFICATION = 7

    /** For each reminder, the last ring made: no two for the same quarter of an hour. */
    internal const val RUNG = "reminder_rings"
}

/** Our own alarm, and the moments when Android forgets the alarms or when they no longer fall at the right time. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        if (action !in ACTIONS) return
        val pending = goAsync()
        val app = context.applicationContext
        worker.execute {
            try {
                ReminderAlarms.update(app)
            } finally {
                pending?.finish()
            }
        }
    }

    private companion object {
        val ACTIONS = setOf(ReminderAlarms.ACTION_RING, Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED)
        val worker = Executors.newSingleThreadExecutor()
    }
}
