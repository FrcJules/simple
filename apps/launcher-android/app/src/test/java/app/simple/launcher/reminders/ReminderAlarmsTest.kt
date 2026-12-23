package app.simple.launcher.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.Notification
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.ZoneId
import java.time.ZonedDateTime

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR")
class ReminderAlarmsTest {
    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val prefs get() = app.getSharedPreferences("test_reminders", Context.MODE_PRIVATE)
    private val eight = ZonedDateTime.of(2027, 1, 5, 8, 0, 0, 0, ZoneId.of("Europe/Paris"))
    private val alarms get() = shadowOf(app.getSystemService(AlarmManager::class.java))
    private val shown get() = shadowOf(app.getSystemService(NotificationManager::class.java)).allNotifications
    private lateinit var store: ReminderStore

    @Before
    fun fresh() {
        prefs.edit().clear().commit()
        app.getSharedPreferences(ReminderAlarms.RUNG, Context.MODE_PRIVATE).edit().clear().commit()
        store = ReminderStore(prefs) { eight.minusDays(2).toInstant().toEpochMilli() }
        ReminderStore.replaceInstanceForTests(store)
        shadowOf(app).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @After
    fun reset() = ReminderStore.replaceInstanceForTests(null)

    @Test
    fun oneAlarmForTheNextReminderAndNoneWithoutReminders() {
        store.add("Médicaments du matin", 8 * 60)
        store.add("Volets", 20 * 60)
        ReminderAlarms.update(app, eight.minusMinutes(5))
        assertEquals(eight.toInstant().toEpochMilli(), alarms.scheduledAlarms.single().triggerAtTime)
        // Too far away: Android is asked for an earlier moment first, and nothing rings then.
        ReminderAlarms.update(app, eight.minusHours(1))
        assertTrue(alarms.scheduledAlarms.single().triggerAtTime < eight.toInstant().toEpochMilli())
        assertTrue(shown.isEmpty())
        store.all.value.forEach { store.remove(it.id) }
        ReminderAlarms.update(app, eight.minusHours(1))
        assertTrue(alarms.scheduledAlarms.isEmpty())
    }

    @Test
    fun itRingsUntilItIsDoneAndTheNotificationDoesNotSayWhat() {
        store.add("Médicaments du matin", 8 * 60)
        ReminderAlarms.update(app, eight)
        val n = shown.single()
        assertEquals("Un rappel", n.extras.getCharSequence(Notification.EXTRA_TITLE).toString())
        assertFalse(n.extras.keySet().any { "Médicaments" in n.extras.get(it).toString() })
        assertEquals(3 * 3_600_000L, n.timeoutAfter) // gone with the home screen's, not still there in the evening
        assertTrue(n.flags and Notification.FLAG_LOCAL_ONLY != 0)
        store.done(store.all.value.single().id, eight.toLocalDate().toEpochDay())
        ReminderAlarms.update(app, eight.plusMinutes(15))
        assertTrue(shown.isEmpty())
    }

    @Test
    fun anotherRemindersAlarmDoesNotMakeThisOneRingAgain() {
        store.add("Médicaments du matin", 8 * 60)
        store.add("Volets", 8 * 60 + 5)
        ReminderAlarms.update(app, eight)
        app.getSystemService(NotificationManager::class.java).cancelAll()
        ReminderAlarms.update(app, eight.plusMinutes(5))
        assertEquals(1, shown.size)
        assertTrue(shown.single().extras.getCharSequence(Notification.EXTRA_TEXT).toString().contains("08:05"))
    }

    /** Only our alarm and the system's own messages wake it up. */
    @Test
    fun theReceiverIgnoresAnythingElse() {
        store.add("Volets", 20 * 60)
        ReminderReceiver().onReceive(app, Intent("app.other.ACTION"))
        Thread.sleep(200)
        assertTrue(alarms.scheduledAlarms.isEmpty())
        ReminderReceiver().onReceive(app, Intent(Intent.ACTION_BOOT_COMPLETED))
        repeat(50) { if (alarms.scheduledAlarms.isEmpty()) Thread.sleep(50) }
        assertEquals(1, alarms.scheduledAlarms.size)
    }

    @Test
    fun takenBackItIsAskedAgain() {
        store.add("Médicaments du matin", 8 * 60)
        val due = ReminderTimes.due(store.all.value, eight).single()
        store.done(due.reminder.id, due.day)
        assertTrue(ReminderTimes.due(store.all.value, eight).isEmpty())
        store.undo(due.reminder.id, due.day)
        assertEquals(due.day, ReminderTimes.due(store.all.value, eight).single().day)
    }

    @Test
    fun remindersSurviveARestartAndAreBounded() {
        assertFalse(store.add("   ", 60))
        repeat(ReminderStore.MAX) { assertTrue(store.add("Rappel $it", 60 * it)) }
        assertFalse(store.add("De trop", 0))
        assertEquals(store.all.value, ReminderStore(prefs).all.value)
        prefs.edit().putString("reminders", "{broken").commit()
        assertTrue(ReminderStore(prefs).all.value.isEmpty())
    }

    @Test
    fun whatItSaysIsKeptOutOfLogs() = assertFalse(Reminder("a", "Insuline", 1, 0).toString().contains("Insuline"))

    @Test
    fun withoutPermissionNothingRings() {
        shadowOf(app).denyPermissions(Manifest.permission.POST_NOTIFICATIONS)
        store.add("Médicaments du matin", 8 * 60)
        ReminderAlarms.update(app, eight)
        assertNull(shown.firstOrNull())
    }
}
