package app.simple.launcher

import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.ContactsContract
import android.provider.ContactsContract.CommonDataKinds.Phone
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Somebody with a landline and a mobile: which one is called, which one receives the messages. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ContactNumbersTest {
    private class Row(val number: String, val type: Int, val default: Boolean = false)

    private class Contacts : ContentProvider() {
        override fun onCreate() = true
        override fun query(uri: Uri, columns: Array<out String>?, selection: String?, args: Array<out String>?, order: String?): Cursor =
            MatrixCursor(columns!!).apply {
                rows.forEach { r ->
                    addRow(columns.map {
                        when (it) {
                            Phone.CONTACT_ID -> 1L
                            Phone.DISPLAY_NAME -> "Marie"
                            Phone.NUMBER -> r.number
                            Phone.TYPE -> r.type
                            Phone.IS_SUPER_PRIMARY -> if (r.default) 1 else 0
                            else -> null
                        }
                    })
                }
            }
        override fun getType(uri: Uri): String? = null
        override fun insert(uri: Uri, values: ContentValues?): Uri? = null
        override fun delete(uri: Uri, where: String?, args: Array<out String>?) = 0
        override fun update(uri: Uri, values: ContentValues?, where: String?, args: Array<out String>?) = 0
    }

    private fun contact(vararg r: Row): Contact {
        rows = r.toList()
        Robolectric.buildContentProvider(Contacts::class.java).create(ContactsContract.AUTHORITY)
        return ContactsRepository(ApplicationProvider.getApplicationContext<Context>().contentResolver).all().single()
    }

    private val home = Row("0123456789", Phone.TYPE_HOME)
    private val mobile = Row("0611223344", Phone.TYPE_MOBILE)

    @Test
    fun theMobileIsCalledAndWrittenToWhateverTheOrder() {
        for (c in listOf(contact(home, mobile), contact(mobile, home))) {
            assertEquals(mobile.number, c.number)
            assertEquals(mobile.number, c.textNumber)
        }
    }

    @Test
    fun aLandlineChosenByTheFamilyIsCalledButMessagesGoToTheMobile() {
        val default = Row(home.number, Phone.TYPE_HOME, default = true)
        for (c in listOf(contact(default, mobile), contact(mobile, default))) {
            assertEquals(home.number, c.number)
            assertEquals(mobile.number, c.textNumber)
        }
    }

    @Test
    fun aSingleNumberServesForBoth() {
        val c = contact(home)
        assertEquals(home.number, c.number)
        assertEquals(home.number, c.textNumber)
    }

    @Test
    fun emergencyNumbersCanBeCalledButNotWrittenTo() {
        for (n in listOf("15", "17", "18", "112")) assertEquals(true, isCallable(n))
        assertEquals(false, isDialable("15"))
        assertEquals(false, isCallable("5"))
        assertEquals(false, isCallable("*#06#"))
    }

    private companion object {
        var rows: List<Row> = emptyList()
    }
}
