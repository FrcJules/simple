package app.simple.launcher.notifications

import android.app.Notification
import android.content.Context
import android.os.Process
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.Person
import androidx.test.core.app.ApplicationProvider
import app.simple.launcher.messages.MessageStore
import app.simple.launcher.messages.StoredMessage
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** WhatsApp shows the same lines again and again in its notification: each is kept once, and none is lost. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ListenerWhatsAppTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val now = System.currentTimeMillis()
    private lateinit var store: MessageStore
    private lateinit var listener: SimpleNotificationListener
    private val marie = Person.Builder().setName("Marie").build()

    @Before
    fun fresh() {
        context.getSharedPreferences("message_marks", Context.MODE_PRIVATE).edit().clear().commit()
        store = MessageStore(context, dbName = null, legacyFile = null)
        MessageStore.replaceInstanceForTests(store)
        listener = Robolectric.setupService(SimpleNotificationListener::class.java)
    }

    @After
    fun reset() {
        listener.onListenerDisconnected()
        MessageStore.replaceInstanceForTests(null)
    }

    /** [lines]: text, minutes ago, and who wrote it (null: this phone). */
    private fun chat(vararg lines: Triple<String, Int, Person?>): StatusBarNotification {
        val style = NotificationCompat.MessagingStyle(Person.Builder().setName("Moi").build())
        lines.forEach { (text, ago, who) -> style.addMessage(text, now - ago * 60_000L, who) }
        val n: Notification = NotificationCompat.Builder(context, "chats").setSmallIcon(android.R.drawable.sym_action_chat)
            .setContentTitle("Marie").setContentText(lines.last().first).setCategory("msg").setStyle(style).build()
        return StatusBarNotification("com.whatsapp", "com.whatsapp", 1, "marie", 0, 0, 0, n, Process.myUserHandle(), now)
    }

    private fun waitFor(vararg texts: String) {
        val end = System.currentTimeMillis() + 5_000
        while (store.messages.value.map { it.text } != texts.toList() && System.currentTimeMillis() < end) Thread.sleep(10)
        assertEquals(texts.toList(), store.messages.value.map { it.text })
    }

    @Test
    fun twoMessagesInOneNotificationAreBothKeptOnce() {
        listener.onNotificationPosted(chat(Triple("Bonjour papa", 3, marie), Triple("Tu vas bien ?", 2, marie)))
        listener.onNotificationPosted(chat(Triple("Bonjour papa", 3, marie), Triple("Tu vas bien ?", 2, marie), Triple("À demain", 1, marie)))
        waitFor("Bonjour papa", "Tu vas bien ?", "À demain")
    }

    @Test
    fun messagesShownBeforeSimpleListenedAreRead() {
        shadowOf(listener).addActiveNotification(chat(Triple("Bonjour papa", 30, marie)))
        listener.onListenerConnected()
        waitFor("Bonjour papa")
    }

    /** WhatsApp adds our own answer to its notification. */
    @Test
    fun whatWasWrittenOnThisPhoneIsNotAMessageReceived() {
        listener.onNotificationPosted(chat(Triple("Bonjour papa", 3, marie), Triple("Bonjour ma fille", 2, null), Triple("Tu viens ?", 1, marie)))
        waitFor("Bonjour papa", "Tu viens ?")
    }

    @Test
    fun whatTheFamilyErasedDoesNotComeBack() {
        listener.onNotificationPosted(chat(Triple("Bonjour papa", 3, marie)))
        waitFor("Bonjour papa")
        store.clear()
        assertEquals(0, store.addShown(ShownChat.messages(chat(Triple("Bonjour papa", 3, marie)).notification, Incoming.Message("Marie", Channel.WHATSAPP, "Bonjour papa"), false, now, now)))
    }

    /** Kept by an earlier version, under a random id. */
    @Test
    fun aMessageKeptBeforeTheUpdateIsNotDoubled() {
        store.add(StoredMessage("random", "Marie", Channel.WHATSAPP, "Bonjour papa", now - 3 * 60_000L + 900))
        val shown = ShownChat.messages(chat(Triple("Bonjour papa", 3, marie)).notification, Incoming.Message("Marie", Channel.WHATSAPP, "Bonjour papa"), false, now, now)
        assertEquals(0, store.addShown(shown))
    }
}
