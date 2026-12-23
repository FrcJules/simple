package app.simple.launcher.notifications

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
        val extras = sbn.notification.extras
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
        // Registered before the duplicate filter: WhatsApp often re-posts a notification with a fresh PendingIntent.
        if (incoming is Incoming.Message && incoming.channel == Channel.WHATSAPP && !isGroupConversation(extras)) {
            ReplyRegistry.findReplyAction(sbn.notification)?.let { (action, inputs) ->
                ReplyRegistry.put(sbn.key, ThreadKey.of(Channel.WHATSAPP, null, incoming.from), sbn.packageName, sbn.notification.shortcutId, action, inputs)
            }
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
     * Calls missed while Simple was not listening (restart, update, access just given) are still in the notification bar. Missed calls
     * only: the store knows those it already has by their time, while a message read again would appear twice.
     */
    override fun onListenerConnected() {
        val shown = runCatching { activeNotifications }.getOrNull() ?: return
        for (sbn in shown) {
            if (!NotificationParser.isWatched(sbn.packageName)) continue
            if (sbn.notification.flags and (Notification.FLAG_GROUP_SUMMARY or Notification.FLAG_ONGOING_EVENT) != 0) continue
            val raw = read(sbn)
            val call = NotificationParser.parse(raw) as? Incoming.MissedCall ?: continue
            val at = callTime(sbn, raw)
            save { MissedCallStore.get(applicationContext).add(call.from, at) }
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
        ReplyRegistry.clear() // the actions are only valid while we see the notifications
        callTimes.clear()
    }

    private companion object {
        val duplicates = DuplicateFilter()

        /** By notification key, then by its words. In memory only; the listener's callbacks all come on the main thread. */
        val callTimes = HashMap<String, HashMap<String, Long>>()
        val worker: java.util.concurrent.ExecutorService = java.util.concurrent.Executors.newSingleThreadExecutor()
    }
}
