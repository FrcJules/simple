package app.simple.launcher.sms

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.simple.launcher.messages.MessageStatus
import app.simple.launcher.messages.MessageStore
import app.simple.launcher.messages.StoredMessage
import app.simple.launcher.notifications.Channel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SmsRetryTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()
    private val dbName = "sms-retry-test.db"
    private lateinit var store: MessageStore
    private val gateway = FakeGateway()
    private val sent = mutableListOf<String>()

    @Before fun setUp() {
        context.deleteDatabase(dbName)
        store = MessageStore(context, dbName, legacyFile = null)
        store.add(message("sms-42", MessageStatus.FAILED))
    }

    @After fun tearDown() { context.deleteDatabase(dbName) }

    private fun message(id: String, status: MessageStatus) =
        StoredMessage(id, "Marie", Channel.SMS, "Bonjour", 1_000L, read = true, outgoing = true, address = "0611223344", status = status)

    private fun retry(send: () -> SendResult = { SendResult.Started("sms-${100 + sent.size}") }) = SmsRetry(store, gateway) { address, text, name ->
        send().also {
            sent += "$address $text $name"
            if (it is SendResult.Started) store.add(message(it.messageId, MessageStatus.SENDING))
        }
    }

    @Test
    fun theNewMessageTakesThePlaceOfTheOneThatFailed() {
        assertTrue(retry().retry("sms-42") is SendResult.Started)
        assertEquals(listOf("0611223344 Bonjour Marie"), sent)
        assertEquals(listOf("sms-100"), store.messages.value.map { it.id })
        assertEquals(listOf(42L), gateway.deleted) // nor does the phone keep the failed one
    }

    @Test
    fun twoTouchesSendItOnce() {
        val retry = retry()
        retry.retry("sms-42")
        assertNull(retry.retry("sms-42"))
        assertNull(retry.retry("sms-100")) // on its way
        assertEquals(1, sent.size)
        assertEquals(1, store.count())
    }

    @Test
    fun refusedOrBrokenItStaysAsNotSentAndCanBeTriedAgain() {
        assertEquals(SendResult.InvalidNumber, retry { SendResult.InvalidNumber }.retry("sms-42"))
        assertEquals(MessageStatus.FAILED, store.status("sms-42"))
        retry { throw IllegalStateException("no room left") }.retry("sms-42")
        assertEquals(MessageStatus.FAILED, store.status("sms-42"))
        assertTrue(gateway.deleted.isEmpty())
        assertTrue(retry().retry("sms-42") is SendResult.Started)
    }
}
