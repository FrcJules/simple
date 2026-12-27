package app.simple.launcher.notifications

import app.simple.launcher.messages.TextSafety
import android.app.Notification
import androidx.core.app.NotificationCompat
import app.simple.launcher.messages.MessageStore
import app.simple.launcher.messages.StoredMessage
import app.simple.launcher.messages.ThreadKey
import java.security.MessageDigest

/**
 * The messages a WhatsApp notification shows. For a chat with one person it lists all those not read yet, with their times: reading only
 * its last line would lose the first of two messages that come together. A group keeps its last line only, as before.
 */
object ShownChat {
    private const val MAX_LINES = 25

    fun messages(n: Notification, incoming: Incoming.Message, group: Boolean, postedAt: Long, nowMs: Long): List<StoredMessage> {
        val style = NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)
        val lines = style?.messages.orEmpty()
        val said = n.`when`.takeIf { it > 0 } ?: postedAt
        if (group || lines.isEmpty()) return listOf(message(incoming, incoming.text, lines.lastOrNull()?.timestamp ?: said, nowMs))
        return lines.takeLast(MAX_LINES).mapNotNull { line ->
            val text = TextSafety.clean(line.text?.toString().orEmpty()).trim()
            // Without a person: written on this phone (our own answer, which WhatsApp adds to its notification).
            if (line.person == null || text.isEmpty() || SensitiveText.looksSensitive(text)) null
            else message(incoming, text.take(NotificationParser.MAX_TEXT), line.timestamp, nowMs)
        }
    }

    private fun message(incoming: Incoming.Message, text: String, at: Long, nowMs: Long): StoredMessage {
        val key = "${ThreadKey.of(incoming.channel, null, incoming.from)}|$at|$text"
        val id = MessageStore.SHOWN_PREFIX + MessageDigest.getInstance("SHA-256").digest(key.toByteArray()).take(12).joinToString("") { "%02x".format(it) }
        return StoredMessage(id, incoming.from, incoming.channel, text, minOf(at, nowMs))
    }
}
