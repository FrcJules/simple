package app.simple.launcher.reminders

import android.app.Application
import android.content.Context
import android.os.Looper
import androidx.test.core.app.ApplicationProvider
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR")
class RemindersViewModelTest {
    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val prefs get() = app.getSharedPreferences("test_reminders_vm", Context.MODE_PRIVATE)
    private lateinit var store: ReminderStore
    private val saved get() = store.all.value.single()

    @Before
    fun fresh() {
        prefs.edit().clear().commit()
        store = ReminderStore(prefs)
        ReminderStore.replaceInstanceForTests(store)
        store.add("Arroser", 8 * 60)
    }

    @After
    fun reset() = ReminderStore.replaceInstanceForTests(null)

    private fun waitFor(done: () -> Boolean) {
        repeat(100) {
            shadowOf(Looper.getMainLooper()).idle()
            if (done()) return
            Thread.sleep(20)
        }
        assertTrue("not in time", done())
    }

    @Test
    fun itIsWrittenAtOnceAndCanBeTakenBackForAFewSeconds() {
        val vm = RemindersViewModel(app)
        vm.done(DueReminder(saved, day = 100))
        assertNotNull(vm.noted.value)
        waitFor { saved.doneDay == 100L } // not after the eight seconds: the phone may be switched off
        vm.undo()
        waitFor { vm.noted.value == null }
        assertEquals(99L, saved.doneDay)
    }

    @Test
    fun afterAFewSecondsItIsOver() {
        val vm = RemindersViewModel(app)
        vm.done(DueReminder(saved, day = 100))
        waitFor { saved.doneDay == 100L }
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(RemindersViewModel.UNDO_MS + 100))
        assertNull(vm.noted.value)
        vm.undo()
        assertEquals(100L, saved.doneDay)
    }
}
