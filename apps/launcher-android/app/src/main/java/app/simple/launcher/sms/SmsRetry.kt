package app.simple.launcher.sms

import app.simple.launcher.messages.MessageStatus
import app.simple.launcher.messages.MessageStore

/**
 * "Réessayer" under a text that did not leave: sends it again to the number it was meant for, and the new message takes the place of the
 * old one. Two touches send it once.
 */
class SmsRetry(private val store: MessageStore, private val gateway: SmsProviderGateway, private val send: (address: String, text: String, name: String) -> SendResult) {
    /** Null when there was nothing to send again (already on its way). */
    fun retry(messageId: String): SendResult? {
        val m = store.get(messageId) ?: return null
        val address = m.address ?: return null
        if (!m.outgoing || m.mms || !store.claimFailed(messageId)) return null
        val result = try {
            send(address, m.text, m.from)
        } catch (e: RuntimeException) {
            null // refused before anything left: the message stays, still "not sent"
        }
        if (result !is SendResult.Started) {
            store.setStatus(messageId, MessageStatus.FAILED)
            return result ?: SendResult.NotDefaultApp
        }
        store.remove(messageId)
        messageId.removePrefix("sms-").toLongOrNull()?.let(gateway::delete) // "sms-<row>": the system's own record of it
        return result
    }
}
