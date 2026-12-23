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
import androidx.core.content.ContextCompat
import app.simple.launcher.MainActivity
import app.simple.launcher.R
import java.time.ZonedDateTime
import java.util.concurrent.Executors

/** Rings for the reminders. Android is asked for "about this time" (no exact-alarm permission): a few minutes late is possible. */
object ReminderAlarms {
    /** Keeps exactly one wake-up planned, for the next reminder; none when there is no reminder. */
    fun schedule(context: Context, now: ZonedDateTime = ZonedDateTime.now()) {
        val alarms = context.getSystemService(AlarmManager::class.java) ?: return
        val wake = PendingIntent.getBroadcast(
            context, 0, Intent(context, ReminderReceiver::class.java).setAction(ACTION_RING), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val next = ReminderTimes.next(ReminderStore.get(context).all.value, now)
        if (next == null) alarms.cancel(wake) else alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.toInstant().toEpochMilli(), wake)
    }

    /** Rings for what is due and not answered, and takes back what no longer is. */
    fun ring(context: Context, now: ZonedDateTime = ZonedDateTime.now()) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val all = ReminderStore.get(context).all.value
        val due = ReminderTimes.due(all, now).associateBy { it.reminder.id }
        all.filter { it.id !in due }.forEach { silence(context, it.id) }
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return // still on the home screen
        manager.createNotificationChannel(NotificationChannel(CHANNEL, context.getString(R.string.reminder_channel), NotificationManager.IMPORTANCE_HIGH))
        due.values.filter { ReminderTimes.rings(it, now) }.forEach { manager.notify(it.reminder.id, NOTIFICATION, notification(context, it.reminder)) }
    }

    fun silence(context: Context, id: String) {
        context.getSystemService(NotificationManager::class.java)?.cancel(id, NOTIFICATION)
    }

    private fun notification(context: Context, r: Reminder): android.app.Notification {
        val open = PendingIntent.getActivity(
            context, 1, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        // It may be about health: a locked screen only says that there is a reminder.
        val public = NotificationCompat.Builder(context, CHANNEL).setSmallIcon(R.drawable.ic_stat_simple).setContentTitle(context.getString(R.string.reminder_public)).build()
        return NotificationCompat.Builder(context, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_simple)
            .setContentTitle(r.label)
            .setContentText(context.getString(R.string.reminder_planned, r.time))
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPublicVersion(public)
            .setContentIntent(open)
            .build()
    }

    const val ACTION_RING = "app.simple.launcher.RING_REMINDER"
    const val CHANNEL = "reminders"
    private const val NOTIFICATION = 7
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
                // A clock that is set only moves the next alarm; it does not ring again for what already rang.
                if (action == ReminderAlarms.ACTION_RING || action == Intent.ACTION_BOOT_COMPLETED) ReminderAlarms.ring(app)
                ReminderAlarms.schedule(app)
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
