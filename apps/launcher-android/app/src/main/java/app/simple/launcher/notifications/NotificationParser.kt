package app.simple.launcher.notifications

import app.simple.launcher.isDialable
import app.simple.launcher.messages.TextSafety

enum class Channel(val wire: String) { SMS("sms"), WHATSAPP("whatsapp") }

/** Notification.CATEGORY_MESSAGE is "msg". The few fields of a notification we look at. Nothing else is read (see ADR 0002). */
data class RawNotification(val packageName: String, val title: String?, val text: String?, val category: String?)

sealed interface Incoming {
    data class MissedCall(val from: String) : Incoming
    data class Message(val from: String, val channel: Channel, val text: String) : Incoming
}

/**
 * Turns whitelisted notifications into events. Anything from another app returns null without being inspected.
 * Notification layouts differ per app and per vendor: keep the rules here, covered by tests.
 */
object NotificationParser {
    const val MAX_NAME = 60
    const val MAX_TEXT = 500

    private val dialerPackages = setOf(
        "com.google.android.dialer", "com.android.dialer", "com.samsung.android.dialer",
        "com.samsung.android.incallui", "com.android.server.telecom", "com.android.incallui",
    )
    private val smsPackages = setOf("com.google.android.apps.messaging", "com.samsung.android.messaging", "com.android.mms", "com.android.messaging")
    private val whatsappPackages = setOf("com.whatsapp", "com.whatsapp.w4b")
    /** "Appel manqué", "3 appels manqués", "Appel en absence", and WhatsApp's "Appel vocal manqué", "Missed video call"… */
    private val missedLabel = Regex("""appels? (?:(?:vocal|vocaux|vidéo) )?(?:de groupe )?(?:manqués?|en absence)|missed (?:(?:group|voice|video) )*calls?""", RegexOption.IGNORE_CASE)

    /** A group is not somebody to call back. */
    private val groupCall = Regex("""appels? (?:(?:vocal|vocaux|vidéo) )?de groupe|group (?:(?:voice|video) )?call""", RegexOption.IGNORE_CASE)

    /** Invisible characters some phone apps put around numbers (writing direction): they would hide that it is a number. */
    private val invisible = Regex("""\p{Cf}""")
    private val blanks = Regex("""\s+""")

    /** "Marie (2)": how many times she called. */
    private val callCount = Regex("""\s*\(\d{1,2}\)$""")
    private val unreadSuffix = Regex("""\s*\(\d+\s+\S+\)\s*$""")

    /** Whether this is a messaging app whose notifications Simple reads as SMS. */
    fun isSmsApp(packageName: String) = packageName in smsPackages

    /** Checked first by the listener so notifications from other apps are never read at all. The phone app: for missed calls only (ADR 0009). */
    fun isWatched(packageName: String) = packageName in smsPackages || packageName in whatsappPackages || packageName in dialerPackages

    /** Of the phone app, only missed calls matter: anything else it posts leaves no trace at all, not even in the family's diagnostic. */
    fun isPhoneApp(packageName: String) = packageName in dialerPackages

    fun parse(n: RawNotification): Incoming? {
        val title = n.title?.trim().orEmpty()
        val text = n.text?.trim().orEmpty()
        return when (n.packageName) {
            in dialerPackages -> missedCall(n.category, title, text)
            in smsPackages -> message(n.category, title, text, Channel.SMS)
            in whatsappPackages -> when {
                title.equals("WhatsApp", ignoreCase = true) -> null
                n.category == "msg" -> message(n.category, title, text, Channel.WHATSAPP) // even if somebody writes "appel manqué"
                else -> missedCall(n.category, title, text)
            }
            else -> null
        }
    }

    /** Why [parse] returned nothing for a watched app, in words for the family's diagnostic (no name, no text). */
    fun rejectionReason(n: RawNotification): String {
        val title = n.title?.trim().orEmpty()
        val text = n.text?.trim().orEmpty()
        return when {
            n.packageName in dialerPackages -> "not a missed call"
            n.packageName in whatsappPackages && title.equals("WhatsApp", ignoreCase = true) -> "WhatsApp summary (no sender)"
            n.category != "msg" -> "category ${knownCategory(n.category)}, not a message"
            title.isEmpty() -> "no sender"
            text.isEmpty() -> "no text"
            SensitiveText.looksSensitive(text) -> "looks like a code (kept private)"
            else -> "not understood"
        }
    }

    /** The category comes from another app: only a closed list of Android's own names is ever written down. */
    private fun knownCategory(category: String?): String = when (category) {
        null, "" -> "empty"
        "call", "email", "event", "msg", "promo", "recommendation", "social", "status", "sys", "transport", "progress", "reminder", "alarm", "err", "service" -> category
        else -> "other"
    }

    private fun isMissedCallLabel(s: String) = missedLabel.containsMatchIn(s)

    private fun missedCall(category: String?, title: String, text: String): Incoming? {
        val titleIsLabel = isMissedCallLabel(title)
        val textIsLabel = isMissedCallLabel(text)
        if (titleIsLabel && textIsLabel) return null // "Appels manqués / 3 appels manqués": nobody is named
        // The category alone: with two texts and no known label, nothing says which one is the caller.
        if (!titleIsLabel && !textIsLabel && (category != "missed_call" || text.isNotEmpty())) return null
        if (groupCall.containsMatchIn(if (titleIsLabel) title else text)) return null
        // Dialers put either the label in the title and the caller in the text, or the opposite.
        val name = callerName(if (titleIsLabel) text else title)
        return if (name.isEmpty()) null else Incoming.MissedCall(name)
    }

    /** One line, without the characters that can make a name read differently from what it is. */
    private fun callerName(s: String): String {
        val clean = TextSafety.clean(s).replace(blanks, " ").trim().replace(callCount, "")
        val bare = clean.replace(invisible, "")
        return (if (isDialable(bare)) bare else clean).take(MAX_NAME).trim()
    }

    /** Only real conversation messages (category "msg"): skips "sending…", system and promotional notifications. */
    private fun message(category: String?, title: String, text: String, channel: Channel): Incoming? {
        if (category != "msg") return null
        val from = title.replace(unreadSuffix, "").take(MAX_NAME).trim()
        if (from.isEmpty() || text.isEmpty() || SensitiveText.looksSensitive(text)) return null
        return Incoming.Message(from, channel, text.take(MAX_TEXT))
    }
}
