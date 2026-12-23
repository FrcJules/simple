package app.simple.launcher.calls

import android.app.Application
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Looper
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.test.core.app.ApplicationProvider
import app.simple.launcher.Contact
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

/** Who is shown, who can be called back and with which number. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "fr-rFR")
class MissedCallsViewModelTest {
    /** The phone's contacts, with a lookup by number as loose as the real one (the last seven digits). */
    class FakeContacts : ContentProvider() {
        override fun onCreate() = true
        override fun query(uri: Uri, projection: Array<String>?, selection: String?, args: Array<String>?, sort: String?): Cursor {
            if (refused) throw SecurityException("no contacts permission")
            val columns = projection!!
            val rows = when {
                uri.path!!.startsWith("/phone_lookup/") -> people.filter { digits(it.number).takeLast(7) == digits(uri.lastPathSegment!!).takeLast(7) }
                selection!!.startsWith(Phone.DISPLAY_NAME) -> people.filter { it.name.equals(args!![0], ignoreCase = true) }
                else -> people.filter { it.id in Regex("\\d+").findAll(selection.substringAfter("(")).map { m -> m.value.toLong() } }
            }
            return MatrixCursor(columns).apply {
                rows.forEach { p ->
                    addRow(columns.map {
                        when (it) {
                            Phone.CONTACT_ID -> p.id
                            Phone.DISPLAY_NAME -> p.name
                            Phone.NUMBER -> p.number
                            else -> null
                        }
                    })
                }
            }
        }

        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, s: String?, a: Array<String>?) = 0
        override fun update(uri: Uri, v: ContentValues?, s: String?, a: Array<String>?) = 0
    }

    private companion object {
        var people = listOf<Contact>()
        var refused = false
        fun digits(s: String) = s.filter { it.isDigit() }
    }

    private val app: Application get() = ApplicationProvider.getApplicationContext()
    private val now = 1_800_000_000_000L
    private val marie = Contact(1, "Marie", "06 12 34 56 78", null)
    private lateinit var store: MissedCallStore

    @Before
    fun fresh() {
        people = listOf(marie)
        refused = false
        Robolectric.setupContentProvider(FakeContacts::class.java, ContactsContract.AUTHORITY)
        val prefs = app.getSharedPreferences("test_missed_vm", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()
        store = MissedCallStore(prefs) { now }
        MissedCallStore.replaceInstanceForTests(store)
    }

    @After
    fun reset() = MissedCallStore.replaceInstanceForTests(null)

    private fun waitFor(what: String, condition: () -> Boolean) {
        val end = System.currentTimeMillis() + 5_000
        while (!condition()) {
            assertTrue("never happened: $what", System.currentTimeMillis() < end)
            shadowOf(Looper.getMainLooper()).idle()
            Thread.sleep(10)
        }
    }

    private fun shownFor(from: String): MissedCallItem {
        store.add(from, now - 1_000)
        val vm = MissedCallsViewModel(app)
        waitFor("a call to show") { vm.latest.value != null }
        return vm.latest.value!!
    }

    @Test
    fun aRelativeIsFoundByNameOrNumberAndTheirStoredNumberIsTheOneToDial() {
        assertEquals("06 12 34 56 78", shownFor("Marie").contact?.number)
        store.markSeen("Marie", now)
        assertEquals("06 12 34 56 78", shownFor("+33 6 12 34 56 78").contact?.number)
    }

    /** The system finds Marie for this number too (same last digits): calling it back would be calling a stranger. */
    @Test
    fun aNumberThatOnlyLooksLikeARelativesIsUnknown() {
        val item = shownFor("0899 2 34 56 78")
        assertNull(item.contact)
        assertTrue(item.unknown)
    }

    @Test
    fun aNameSharedByTwoPeopleIsNobody() {
        people = listOf(marie, marie.copy(id = 2, number = "0700000002"))
        assertNull(shownFor("Marie").contact)
    }

    @Test
    fun withoutTheContactsPermissionTheNameAloneIsShown() {
        refused = true
        val item = shownFor("Marie")
        assertNull(item.contact)
        assertEquals("Marie", item.call.from)
    }

    @Test
    fun aRelativeComesBeforeAStrangerWhoCalledLater() {
        store.add("Marie", now - 60_000)
        val item = shownFor("0123456789")
        assertEquals("Marie", item.contact?.name)
        assertEquals(1, item.others)
    }

    @Test
    fun cEstVuCanBeTakenBackThenTheNextCallerFollows() {
        store.add("0123456789", now - 60_000)
        store.add("Marie", now - 1_000)
        val vm = MissedCallsViewModel(app)
        waitFor("Marie") { vm.latest.value?.contact?.name == "Marie" }
        vm.markSeen(vm.latest.value!!)
        waitFor("noted") { vm.latest.value?.noted == true }
        assertEquals(2, store.unseen.value.size) // nothing written yet
        vm.undoSeen()
        waitFor("Marie again") { vm.latest.value?.let { it.contact?.name == "Marie" && !it.noted } == true }
        vm.markSeen(vm.latest.value!!)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(MissedCallsViewModel.UNDO_MS + 100))
        waitFor("the next caller") { vm.latest.value?.call?.from == "0123456789" }
        waitFor("the call written as seen") { store.unseen.value.map { it.from } == listOf("0123456789") }
    }

    @Test
    fun aNewCallDuringTheTimeToUndoIsShownAfterwards() {
        store.add("Marie", now - 60_000)
        val vm = MissedCallsViewModel(app)
        waitFor("Marie") { vm.latest.value?.contact != null }
        vm.markSeen(vm.latest.value!!)
        store.add("Marie", now - 1_000)
        shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(MissedCallsViewModel.UNDO_MS + 100))
        waitFor("the new call") { vm.latest.value?.let { it.call.atMs == now - 1_000 && !it.noted } == true }
    }

    @Test
    fun callingSomeoneDealsWithTheirCallsUnderAnyName() {
        store.add("Marie", now - 60_000)
        store.add("0612345678", now - 1_000)
        store.add("0123456789", now - 2_000)
        val vm = MissedCallsViewModel(app)
        vm.called(marie)
        waitFor("only the stranger left") { store.unseen.value.map { it.from } == listOf("0123456789") }
    }
}
