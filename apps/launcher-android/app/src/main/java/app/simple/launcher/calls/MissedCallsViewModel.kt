package app.simple.launcher.calls

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.simple.launcher.Contact
import app.simple.launcher.ContactsRepository
import app.simple.launcher.PeopleChanges
import app.simple.launcher.isDialable
import app.simple.launcher.photos.ContactPhotoStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** A missed call as the home screen shows it. [contact] is null for anyone we do not recognise for certain: then no "Rappeler". */
data class MissedCallItem(val call: MissedCall, val contact: Contact?) {
    val name: String get() = contact?.name ?: call.from
    val displayContact: Contact get() = contact ?: Contact(-1, call.from, "", null)
}

class MissedCallsViewModel(private val app: Application) : AndroidViewModel(app) {
    private val store by lazy { MissedCallStore.get(app) }
    private val tick = MutableStateFlow(0)
    private var seenVersion = -1

    /** The most recent call not dealt with; the next one follows when it is. */
    val latest: StateFlow<MissedCallItem?> = combine(flow { emitAll(store.unseen) }, tick) { calls, _ ->
        calls.firstOrNull(store::isCurrent)?.let { MissedCallItem(it, contactOf(it.from)) }
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** At every return to the home screen: a call may have expired; the contact is looked up again only then. */
    fun refresh() {
        if (latest.value != null || seenVersion != PeopleChanges.version) tick.update { it + 1 }
        seenVersion = PeopleChanges.version
    }

    fun markSeen(item: MissedCallItem) {
        viewModelScope.launch(Dispatchers.IO) { store.markSeen(item.call.from) }
    }

    /** [contact] was called from Simple, by the banner or by "Appeler": their missed calls are dealt with, by name or by number. */
    fun called(contact: Contact) {
        viewModelScope.launch(Dispatchers.IO) {
            store.unseen.value.filter { contactOf(it.from)?.id == contact.id }.forEach { store.markSeen(it.from) }
        }
    }

    /** By number when the notification shows one, by name otherwise (nobody when several contacts share it). */
    private fun contactOf(from: String): Contact? = try {
        val repo = ContactsRepository(app.contentResolver)
        val found = if (isDialable(from)) repo.byNumber(from) else repo.byName(from)
        found?.takeIf { isDialable(it.number) }?.let { it.copy(photoUri = ContactPhotoStore(app).uriFor(it.id) ?: it.photoUri) }
    } catch (e: SecurityException) {
        null // no contacts permission: the name alone
    }
}
