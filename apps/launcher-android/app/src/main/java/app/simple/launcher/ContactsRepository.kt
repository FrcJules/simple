package app.simple.launcher

import android.content.ContentResolver
import android.database.Cursor
import android.net.Uri
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.provider.ContactsContract.PhoneLookup
import android.provider.ContactsContract.Contacts
import android.telephony.PhoneNumberUtils

/** Reads starred contacts: the family stars the people Jean-Pierre should see, no setup screen needed. */
class ContactsRepository(private val resolver: ContentResolver) {
    /** The phone's contacts did not answer (just after a restart, for instance): "nobody" then means "ask again", not "nobody". */
    var unavailable = false
        private set

    /**
     * The contact whose display name is [name] (ignoring case), or null. Used to put a face on a sender.
     * A name is not an identity: when several contacts share it we show none, so a stranger calling themselves
     * "Marie" never borrows the face (or number) of a relative.
     */
    fun byName(name: String): Contact? {
        if (name.isBlank()) return null
        val found = LinkedHashMap<Long, Contact>()
        resolver.query(
            Phone.CONTENT_URI,
            arrayOf(Phone.CONTACT_ID, Phone.DISPLAY_NAME, Phone.NUMBER, Phone.PHOTO_URI),
            "${Phone.DISPLAY_NAME} = ? COLLATE NOCASE",
            arrayOf(name.trim()),
            null,
        ).answered()?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                if (id !in found) {
                    found[id] = Contact(id, c.getString(1).orEmpty(), c.getString(2).orEmpty(), c.getString(3)?.takeIf { it.startsWith("content://") })
                }
            }
        }
        return found.values.singleOrNull()
    }

    /** The contact owning [number] (the system matches the different ways of writing it), or null. */
    fun byNumber(number: String): Contact? {
        if (number.isBlank() || number.any { it.isLetter() }) return null
        val uri = Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number))
        return try {
            resolver.query(uri, arrayOf(PhoneLookup.CONTACT_ID, PhoneLookup.DISPLAY_NAME, PhoneLookup.PHOTO_URI), null, null, null).answered()?.use { c ->
                if (c.moveToFirst()) Contact(c.getLong(0), c.getString(1).orEmpty(), number, c.getString(2)?.takeIf { it.startsWith("content://") }) else null
            }
        } catch (e: SecurityException) {
            null // contacts permission not granted: the number will be shown instead of a name
        }
    }

    /**
     * The contact who has [number] among their own numbers, with the number **as the family wrote it**: that one may be dialled, while
     * [number] comes from outside (a notification). The system's lookup is loose (it compares the last digits), so a number
     * that only looks like a relative's gives null, and so does a number shared by several contacts. [country]: ISO code of the phone's network.
     */
    fun ownerOf(number: String, country: String): Contact? {
        if (number.isBlank() || number.any { it.isLetter() }) return null
        val ids = HashSet<Long>()
        resolver.query(Uri.withAppendedPath(PhoneLookup.CONTENT_FILTER_URI, Uri.encode(number)), arrayOf(PhoneLookup.CONTACT_ID), null, null, null)
            .answered()?.use { c -> while (c.moveToNext()) ids += c.getLong(0) }
        if (ids.isEmpty()) return null
        val found = LinkedHashMap<Long, Contact>()
        resolver.query(
            Phone.CONTENT_URI, arrayOf(Phone.CONTACT_ID, Phone.DISPLAY_NAME, Phone.NUMBER, Phone.PHOTO_URI),
            "${Phone.CONTACT_ID} IN (${ids.joinToString(",")})", null, null, // numbers from the system, never free text
        ).answered()?.use { c ->
            while (c.moveToNext()) {
                val stored = c.getString(2).orEmpty()
                if (sameNumber(stored, number, country)) {
                    found.getOrPut(c.getLong(0)) { Contact(c.getLong(0), c.getString(1).orEmpty(), stored, c.getString(3)?.takeIf { it.startsWith("content://") }) }
                }
            }
        }
        return found.values.singleOrNull()
    }

    private fun sameNumber(a: String, b: String, country: String): Boolean {
        fun plain(n: String) = n.filter { it.isDigit() || it == '+' }
        if (plain(a) == plain(b)) return true
        fun international(n: String) = PhoneNumberUtils.formatNumberToE164(n, country.uppercase(java.util.Locale.ROOT))
        val full = international(a) ?: return false
        return full == international(b)
    }

    private fun Cursor?.answered(): Cursor? = also { if (it == null) unavailable = true }

    fun starred(): List<Contact> = query("${Contacts.STARRED} = 1")

    /** Every contact with a phone number, once each (first number), sorted by name: the pool the family picks from. */
    fun all(): List<Contact> = query(null).sortedBy { it.isService } // stable: the phone's order otherwise

    /** The contacts with these ids, sorted by name. */
    fun byIds(ids: Set<Long>): List<Contact> {
        if (ids.isEmpty()) return emptyList()
        return query("${Phone.CONTACT_ID} IN (${ids.joinToString(",")})") // ids are numbers from our own store, never free text
    }

    private fun query(selection: String?): List<Contact> {
        val projection = arrayOf(Phone.CONTACT_ID, Phone.DISPLAY_NAME, Phone.NUMBER, Phone.PHOTO_URI)
        val seen = LinkedHashMap<Long, Contact>()
        resolver.query(Phone.CONTENT_URI, projection, selection, null, "${Phone.DISPLAY_NAME} COLLATE LOCALIZED ASC").answered()?.use { c ->
            while (c.moveToNext()) {
                val id = c.getLong(0)
                if (id !in seen) {
                    seen[id] = Contact(id, c.getString(1).orEmpty(), c.getString(2).orEmpty(), c.getString(3)?.takeIf { it.startsWith("content://") })
                }
            }
        }
        return seen.values.toList()
    }
}
