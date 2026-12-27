package app.simple.launcher.messages

import app.simple.launcher.notifications.SensitiveText

/**
 * What "Écouter" says: everything received and not opened yet, in order, or else the last message that can be read. A picture or a security
 * code is named, never skipped in silence: the person would think there was nothing else.
 */
object ReadAloud {
    /** The words for what has no text to read, in the phone's language. */
    class Words(val photo: String, val sensitive: String, val receiving: String, val notReceived: String)

    /** Android's voices refuse a text over 4,000 characters. */
    const val MAX_CHARS = 3_900

    fun text(thread: List<StoredMessage>, words: Words): String? {
        val received = thread.filter { !it.outgoing }
        val chosen = received.filter { !it.read }.ifEmpty { listOfNotNull(received.lastOrNull(::readable)) }
        if (chosen.isEmpty()) return null
        val name = chosen.last().from
        // Too much for one go: the newest messages win.
        val said = ArrayDeque<String>()
        var left = MAX_CHARS - name.length - 2
        for (part in chosen.asReversed().map { say(it, words) }) {
            if (part.length + 1 > left && said.isNotEmpty()) break
            said.addFirst(part.take(left.coerceAtLeast(0)))
            left -= part.length + 1
        }
        return "$name.\n" + said.joinToString("\n")
    }

    /** Something can be listened to in this conversation. */
    fun possible(thread: List<StoredMessage>) = thread.any { !it.outgoing && readable(it) }

    private fun readable(m: StoredMessage) = !secret(m) && m.text.isNotBlank()

    /** Looked at again: an old message was judged by the rules of its time. */
    private fun secret(m: StoredMessage) = m.sensitive || SensitiveText.looksSensitive(m.text)

    private fun say(m: StoredMessage, words: Words): String = when {
        secret(m) -> words.sensitive
        m.mms && m.status == MessageStatus.SENDING -> words.receiving
        m.mms && m.status == MessageStatus.FAILED -> words.notReceived
        m.attachments.isEmpty() -> m.text
        m.text.isBlank() -> words.photo
        else -> "${m.text}\n${words.photo}"
    }
}
