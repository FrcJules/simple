package app.simple.launcher.messages

import android.app.Application
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import app.simple.launcher.notifications.Channel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MessagesViewModelTest {
    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private lateinit var store: MessageStore

    @Before fun fresh() {
        store = MessageStore(app, null, null)
        MessageStore.replaceInstanceForTests(store)
    }

    @After fun reset() = MessageStore.replaceInstanceForTests(null)

    private fun waitFor(what: String, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!condition()) {
            assertTrue("never happened: $what", System.currentTimeMillis() < end)
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }

    private fun message(n: Int) = StoredMessage("m$n", "Marie", Channel.SMS, "Bonjour $n", n.toLong(), address = "0600000001")

    @Test
    fun aBurstOfMessagesEndsOnTheNewestOne() {
        val vm = MessagesViewModel(app)
        (1..40).forEach { store.add(message(it)); if (it % 10 == 0) vm.refresh() }
        waitFor("the last message") { vm.items.value.singleOrNull()?.message?.id == "m40" }
        waitFor("the badge") { vm.unread.value == 40 }
        assertEquals(40, vm.items.value.single().unread)
    }

    @Test
    fun anEmptyHistoryIsSaidToBeLoaded() {
        val vm = MessagesViewModel(app)
        waitFor("loaded") { vm.loaded.value }
        assertTrue(vm.items.value.isEmpty())
    }
}
