package app.simple.launcher.notifications

import android.app.Notification
import android.content.Context
import android.os.Process
import android.service.notification.StatusBarNotification
import androidx.test.core.app.ApplicationProvider
import app.simple.launcher.calls.MissedCallStore
import app.simple.launcher.messages.MessageDiagnostics
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ListenerMissedCallTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val now = System.currentTimeMillis()
    private lateinit var store: MissedCallStore
    private lateinit var listener: SimpleNotificationListener

    @Before
    fun fresh() {
        val prefs = context.getSharedPreferences("test_missed_listener", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        store = MissedCallStore(prefs) { now }
        MissedCallStore.replaceInstanceForTests(store)
        MessageDiagnostics.clear(context)
        listener = Robolectric.setupService(SimpleNotificationListener::class.java)
    }

    @After
    fun reset() {
        listener.onListenerDisconnected()
        MissedCallStore.replaceInstanceForTests(null)
    }

    @Suppress("DEPRECATION")
    private fun posted(id: Int, title: String, text: String, at: Long, saysWhen: Boolean, pkg: String = "com.google.android.dialer"): StatusBarNotification {
        val n = Notification.Builder(context, "calls").setSmallIcon(android.R.drawable.sym_call_missed)
            .setContentTitle(title).setContentText(text).setWhen(at).setShowWhen(saysWhen).build()
        return StatusBarNotification(pkg, pkg, id, null, 0, 0, 0, n, Process.myUserHandle(), at)
    }

    private fun waitForCalls(vararg times: Long) {
        val end = System.currentTimeMillis() + 5_000
        while (store.unseen.value.map { it.atMs } != times.toList() && System.currentTimeMillis() < end) Thread.sleep(10)
        assertEquals(times.toList(), store.unseen.value.map { it.atMs })
    }

    @Test
    fun theTimeSaidByThePhoneAppIsTheTimeOfTheCall() {
        listener.onNotificationPosted(posted(1, "Appel manqué", "Marie", now - 600_000, saysWhen = true))
        waitForCalls(now - 600_000)
    }

    /** Without a time of its own, a notification posted again looks new: the first time stays, or "C'est vu" would never hold. */
    @Test
    fun aNotificationPostedAgainWithoutATimeKeepsTheFirstOne() {
        listener.onNotificationPosted(posted(2, "Appel manqué", "Marie", now - 600_000, saysWhen = false))
        waitForCalls(now - 600_000)
        store.markSeen("Marie", now)
        shadowOf(listener).addActiveNotification(posted(2, "Appel manqué", "Marie", now - 1_000, saysWhen = false))
        listener.onListenerConnected()
        listener.onNotificationPosted(posted(3, "Appel manqué", "Jules", now - 2_000, saysWhen = true)) // the writes are in order: once Jules is there, Marie was handled
        waitForCalls(now - 2_000)
    }

    @Test
    fun callsMissedWhileNotListeningAreFoundInTheNotificationBar() {
        shadowOf(listener).addActiveNotification(posted(4, "Marie", "Appel manqué", now - 60_000, saysWhen = true))
        shadowOf(listener).addActiveNotification(posted(5, "Marie", "Appel manqué", now - 30_000, saysWhen = true, pkg = "com.bank.app"))
        listener.onListenerConnected()
        waitForCalls(now - 60_000)
    }

    @Test
    fun anythingElseThePhoneAppPostsLeavesNoTrace() {
        listener.onNotificationPosted(posted(6, "Appel en cours", "Marie", now, saysWhen = true))
        assertTrue(MessageDiagnostics.lines(context).isEmpty())
        listener.onNotificationPosted(posted(7, "Appel manqué", "Jules", now - 5_000, saysWhen = true)) // written after anything before it
        waitForCalls(now - 5_000)
    }
}
