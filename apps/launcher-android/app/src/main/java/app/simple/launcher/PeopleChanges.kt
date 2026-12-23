package app.simple.launcher

import android.content.Context
import android.database.ContentObserver
import android.provider.ContactsContract
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Counts what may change a name or a face on screen (the phone's contacts, a photo or a person chosen by the family). The home screen
 * comes to the front dozens of times a day: names and photos are read again only when [version] moved, not at every return.
 * It is a flow because Android tells a contact change late: the visible screen must follow it, or an old number could be called.
 */
object PeopleChanges {
    private val counter = MutableStateFlow(0)
    private var watching = false

    val changes: StateFlow<Int> = counter.asStateFlow()
    val version: Int get() = counter.value

    fun bump() {
        counter.update { it + 1 }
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
