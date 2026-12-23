package app.simple.launcher

import android.content.Context
import android.database.ContentObserver
import android.provider.ContactsContract
import java.util.concurrent.atomic.AtomicInteger

/**
 * Counts what may change a name or a face on screen (the phone's contacts, a photo or a person chosen by the family). The home screen
 * comes to the front dozens of times a day: names and photos are read again only when [version] moved, not at every return.
 */
object PeopleChanges {
    private val counter = AtomicInteger()
    private var watching = false

    val version: Int get() = counter.get()

    fun bump() {
        counter.incrementAndGet()
    }

    /** Follows the phone's contacts for the life of the process. Does nothing without the contacts permission (tried again next time). */
    @Synchronized
    fun watch(context: Context) {
        if (watching) return
        try {
            context.applicationContext.contentResolver.registerContentObserver(ContactsContract.AUTHORITY_URI, true, observer)
            watching = true
            bump() // whatever was read before we were watching may be out of date
        } catch (e: SecurityException) {
            // no permission yet
        }
    }

    private val observer = object : ContentObserver(null) {
        override fun onChange(selfChange: Boolean) = bump()
    }
}
