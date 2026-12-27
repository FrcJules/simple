package app.simple.launcher.messages

import app.simple.launcher.notifications.Channel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReadAloudTest {
    private val words = ReadAloud.Words("Photo", "Message de sécurité", "Photo en cours", "Photo pas arrivée")
    private var at = 0L

    private fun m(text: String, read: Boolean = false, outgoing: Boolean = false, sensitive: Boolean = false, photos: Int = 0, status: MessageStatus = MessageStatus.NONE) =
        StoredMessage(
            "m${++at}", "Marie", Channel.SMS, text, at, read, outgoing, sensitive = sensitive, status = status,
            mms = photos > 0 || status != MessageStatus.NONE, attachments = List(photos) { Attachment("image/jpeg", "/x") },
        )

    @Test
    fun everythingNewIsReadInOrder() =
        assertEquals("Marie.\nUn\nDeux", ReadAloud.text(listOf(m("Ancien", read = true), m("Un"), m("Réponse", outgoing = true), m("Deux")), words))

    @Test
    fun withNothingNewTheLastMessageIsReadAgain() =
        assertEquals("Marie.\nHier", ReadAloud.text(listOf(m("Avant", read = true), m("Hier", read = true), m("", read = true, photos = 1), m("Oui", outgoing = true)), words))

    @Test
    fun whatCannotBeReadIsNamedAndACodeIsNeverSaid() {
        val said = ReadAloud.text(listOf(m("Regarde", photos = 1), m("", photos = 1), m("Code 482913", sensitive = true), m("", status = MessageStatus.SENDING), m("", status = MessageStatus.FAILED)), words)
        assertEquals("Marie.\nRegarde\nPhoto\nPhoto\nMessage de sécurité\nPhoto en cours\nPhoto pas arrivée", said)
    }

    @Test
    fun aVeryLongReadingKeepsTheNewestAndStaysWithinWhatAVoiceAccepts() {
        val said = ReadAloud.text(listOf(m("a".repeat(3_000)), m("b".repeat(3_000)), m("fin")), words)!!
        assertTrue(said.length <= ReadAloud.MAX_CHARS)
        assertTrue(said.endsWith("fin"))
        assertFalse(said.contains("a".repeat(10)))
        assertTrue(ReadAloud.text(listOf(m("c".repeat(9_000))), words)!!.length <= ReadAloud.MAX_CHARS)
    }

    @Test
    fun nothingToReadIsNothing() {
        assertNull(ReadAloud.text(listOf(m("Oui", outgoing = true)), words))
        assertFalse(ReadAloud.possible(listOf(m("", photos = 1), m("Code", sensitive = true))))
        assertFalse(ReadAloud.possible(listOf(m("Votre code : 482913")))) // kept before the rules knew it
        assertTrue(ReadAloud.possible(listOf(m("Bonjour"))))
    }
}
