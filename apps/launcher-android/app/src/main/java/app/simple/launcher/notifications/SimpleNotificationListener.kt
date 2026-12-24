package app.simple.launcher.notifications

import androidx.core.app.NotificationManagerCompat
import android.content.Context
import android.content.ComponentName
import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import app.simple.launcher.R
import app.simple.launcher.calls.MissedCallStore
import app.simple.launcher.messages.MessageDiagnostics
import app.simple.launcher.messages.MessageStore
import app.simple.launcher.messages.StoredMessage
import app.simple.launcher.messages.ThreadKey
import app.simple.launcher.sms.SmsAccess
import app.simple.launcher.sms.SmsComponents
import app.simple.launcher.sms.SmsRole
import java.util.UUID

/** Watches whitelisted apps only; everything else is dropped by [NotificationParser] without being read. */
class SimpleNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (!NotificationParser.isWatched(sbn.packageName)) return // before reading any content
        if (sbn.notification.flags and (Notification.FLAG_GROUP_SUMMARY or Notification.FLAG_ONGOING_EVENT) != 0) return
        val raw = read(sbn)
        val source = shortName(sbn.packageName)
        val incoming = NotificationParser.parse(raw)
        if (incoming == null) {
            if (NotificationParser.isPhoneApp(sbn.packageName)) return
            MessageDiagnostics.record(applicationContext, getString(R.string.diag_notif_ignored, source, NotificationParser.rejectionReason(raw)))
            return
        }
        // When we are the SMS app we receive SMS directly (SmsDeliverReceiver); a copy via another app's notification would double it.
        if (incoming is Incoming.Message && incoming.channel == Channel.SMS && SmsRole.isHeld(applicationContext)) return
        if (incoming is Incoming.Message && incoming.channel == Channel.WHATSAPP) {
            keepChat(sbn, incoming, source)
            return
        }
        if (duplicates.isDuplicate(sbn.key, "${raw.title}|${raw.text}", System.currentTimeMillis())) {
            MessageDiagnostics.record(applicationContext, getString(R.string.diag_notif_seen, source))
            return
        }
        if (incoming is Incoming.MissedCall) {
            val at = callTime(sbn, raw)
            save {
                MissedCallStore.get(applicationContext).add(incoming.from, at)
                MessageDiagnostics.record(applicationContext, getString(R.string.diag_notif_missed, source))
            }
            return
        }
        if (incoming !is Incoming.Message) return
        // Direct mode: the SMS themselves are copied from the system database (a copy made from this notification would double them).
        if (incoming.channel == Channel.SMS && SmsAccess.canRead(applicationContext)) {
            worker.execute { runCatching { SmsComponents.syncNew(applicationContext) } } // never on the main thread: the first copy reads the whole history
            return
        }
        // Kept on the phone so the launcher can show it; nothing leaves the phone.
        val message = StoredMessage(UUID.randomUUID().toString(), incoming.from, incoming.channel, incoming.text, sbn.postTime)
        save {
            MessageStore.get(applicationContext).add(message)
            MessageDiagnostics.record(applicationContext, getString(R.string.diag_notif_message, source)) // said once it is true
        }
    }

    /** A WhatsApp message: how to answer it, and every line its notification shows. Each is kept once, however often it is posted. [found]: it was already in the notification bar. */
    private fun keepChat(sbn: StatusBarNotification, incoming: Incoming.Message, source: String, found: Boolean = false) {
        val group = isGroupConversation(sbn.notification.extras)
        val thread = ThreadKey.of(Channel.WHATSAPP, null, incoming.from)
        // WhatsApp often re-posts a notification with a fresh PendingIntent: always the latest one.
        val listenReply = {
            if (!group) ReplyRegistry.findReplyAction(sbn.notification)?.let { (action, inputs) ->
                ReplyRegistry.put(sbn.key, thread, sbn.packageName, sbn.notification.shortcutId, action, inputs)
            }
        }
        if (!found) listenReply()
        // Without any time of its own, a notification posted again looks new: only its words tell.
        if (sbn.notification.`when` <= 0 && duplicates.isDuplicate(sbn.key, incoming.text, System.currentTimeMillis())) return
        val messages = ShownChat.messages(sbn.notification, incoming, group, sbn.postTime, System.currentTimeMillis())
        save {
            val store = MessageStore.get(applicationContext)
            val added = store.addShown(messages)
            // Found, not just arrived: if somebody else of the same name wrote since, the answer would go to the wrong person.
            if (found && store.lastReceived(thread)?.text == messages.lastOrNull()?.text) listenReply()
            MessageDiagnostics.record(applicationContext, getString(if (added > 0) R.string.diag_notif_message else R.string.diag_notif_seen, source))
        }
    }

    private fun read(sbn: StatusBarNotification): RawNotification {
        val extras = sbn.notification.extras
        return RawNotification(
            packageName = sbn.packageName,
            title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString(),
            text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString(),
            category = sbn.notification.category,
        )
    }

    /**
     * What came while Simple was not listening (restart, update, access just given) is still in the notification bar: missed calls and
     * WhatsApp messages, which both have a time of their own and so are never kept twice. An SMS has none here: it would appear twice.
     */
    override fun onListenerConnected() {
        connected = true
        val shown = runCatching { activeNotifications }.getOrNull() ?: return
        for (sbn in shown) {
            if (!NotificationParser.isWatched(sbn.packageName)) continue
            if (sbn.notification.flags and (Notification.FLAG_GROUP_SUMMARY or Notification.FLAG_ONGOING_EVENT) != 0) continue
            val raw = read(sbn)
            when (val incoming = NotificationParser.parse(raw)) {
                is Incoming.MissedCall -> {
                    val at = callTime(sbn, raw)
                    save { MissedCallStore.get(applicationContext).add(incoming.from, at) }
                }
                is Incoming.Message -> if (incoming.channel == Channel.WHATSAPP) keepChat(sbn, incoming, shortName(sbn.packageName), found = true)
                null -> Unit
            }
        }
    }

    /**
     * The time of the call, the same when its notification is posted again. The app says it (`when`) if it shows it; otherwise `when` is
     * only the time of the posting, and the first one seen is kept for as long as the notification is there.
     */
    private fun callTime(sbn: StatusBarNotification, raw: RawNotification): Long {
        val said = sbn.notification.`when`.takeIf { it > 0 } ?: sbn.postTime
        if (sbn.notification.extras.getBoolean(Notification.EXTRA_SHOW_WHEN, false)) return said
        return callTimes.getOrPut(sbn.key) { HashMap() }.getOrPut("${raw.title}|${raw.text}") { said }
    }

    /**
     * Off the main thread (this process also draws the home screen), one at a time and in order. A full storage loses one line,
     * said in the family's trail; it must never take the home screen down.
     */
    private fun save(write: () -> Unit) = worker.execute {
        runCatching(write).onFailure { MessageDiagnostics.record(applicationContext, getString(R.string.diag_save_error)) }
    }

    private fun shortName(packageName: String) = when (packageName) {
        "com.whatsapp" -> "WhatsApp"
        "com.whatsapp.w4b" -> "WhatsApp Business"
        "com.google.android.apps.messaging" -> "Messages (Google)"
        "com.samsung.android.messaging" -> "Messages (Samsung)"
        "com.android.mms" -> "Messages (Android)"
        else -> getString(R.string.diag_app_phone)
    }

    /** An answer from here could go to a whole group: only one-to-one chats are ever answered. */
    private fun isGroupConversation(extras: android.os.Bundle) =
        extras.getBoolean("android.isGroupConversation", false) || extras.getCharSequence("android.conversationTitle") != null

    override fun onNotificationRemoved(sbn: StatusBarNotification) {
        callTimes.remove(sbn.key)
        if (NotificationParser.isWatched(sbn.packageName)) ReplyRegistry.removeNotification(sbn.key)
    }

    override fun onListenerDisconnected() {
        connected = false
        ReplyRegistry.clear() // the actions are only valid while we see the notifications
        callTimes.clear()
    }

    companion object {
        /** Android is telling us about the notifications right now. */
        @Volatile var connected = false
            private set

        /** Some phones stop listening after an update or to save battery, and never start again: ask for it at each return to Simple. */
        fun wake(context: Context) {
            if (connected || context.packageName !in NotificationManagerCompat.getEnabledListenerPackages(context)) return
            runCatching { requestRebind(ComponentName(context, SimpleNotificationListener::class.java)) }
        }

        private val duplicates = DuplicateFilter()

        /** By notification key, then by its words. In memory only; the listener's callbacks all come on the main thread. */
        private val callTimes = HashMap<String, HashMap<String, Long>>()
        private val worker: java.util.concurrent.ExecutorService = java.util.concurrent.Executors.newSingleThreadExecutor()
    }
}
