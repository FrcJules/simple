package app.simple.launcher.calls

import app.simple.launcher.isCallable
import android.app.Application
import android.telephony.TelephonyManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.simple.launcher.Contact
import app.simple.launcher.ContactsRepository
import app.simple.launcher.isDialable
import app.simple.launcher.photos.ContactPhotoStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
import kotlinx.coroutines.withContext
import java.util.Locale

/**
 * A missed call as the home screen shows it. [contact] is null for anyone we do not recognise for certain: then no "Rappeler".
 * [others]: how many more callers wait behind this one. [noted]: "C'est vu" was just touched and can still be taken back.
 */
data class MissedCallItem(val call: MissedCall, val contact: Contact?, val others: Int = 0, val noted: Boolean = false) {
    /** Somebody the phone does not know: the notification gave a number, or a "name" that is a number in disguise. */
    val unknown: Boolean get() = contact == null && (isDialable(call.from) || call.from.count { it.isDigit() } >= DIGITS_OF_A_NUMBER)

    /** The number to show for someone [unknown]; null when what the notification said is not a plain number. */
    val number: String? get() = call.from.takeIf { contact == null && isDialable(it) }
    val displayContact: Contact get() = contact ?: Contact(-1, if (unknown) "" else call.from, "", null)

    private companion object {
        const val DIGITS_OF_A_NUMBER = 6
    }
}

/** A line of "Derniers appels". [contact] is null for anyone not recognised for certain: shown, never offered to call. */
data class PastCallItem(val call: PastCall, val contact: Contact?) {
    val unknown: Boolean get() = contact == null && !call.placed && call.from.count { it.isDigit() } >= 6
    val displayContact: Contact get() = contact ?: Contact(-1, if (unknown) "" else call.from, "", null)
}

class MissedCallsViewModel(private val app: Application) : AndroidViewModel(app) {
    private val store by lazy { MissedCallStore.get(app) }
    private val tick = MutableStateFlow(0)

    /** "C'est vu" was touched for this one a moment ago. Nothing is written yet, so "Annuler" has nothing to repair. */
    private val noted = MutableStateFlow<MissedCallItem?>(null)

    /** Being written as seen: still in the list for an instant. */
    private val dealtWith = MutableStateFlow<MissedCall?>(null)
    private var noting: Job? = null

    /** Relatives first: a stranger who called later must not hide them. Newest first among each. */
    private val waiting = combine(flow { emitAll(store.unseen) }, tick) { calls, _ ->
        calls.filter(store::isCurrent).map { MissedCallItem(it, contactOf(it.from)) }.sortedBy { it.contact == null }
    }.flowOn(Dispatchers.IO)

    /** The call to show; the next one follows when it is dealt with. */
    val latest: StateFlow<MissedCallItem?> = combine(waiting, noted, dealtWith) { items, justNoted, done ->
        justNoted ?: items.filterNot { it.call == done }.let { it.firstOrNull()?.copy(others = it.size - 1) }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, null)

    /** "Derniers appels", newest first; read only while that screen is open. Null until it has been read. */
    val history: StateFlow<List<PastCallItem>?> = combine(flow { emitAll(store.history) }, tick) { calls, _ ->
        val known = HashMap<String, Contact?>() // the same person several times: looked up once
        calls.map { c -> val who = c.number ?: c.from; PastCallItem(c, known.getOrPut(who) { contactOf(who) }) }
    }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.WhileSubscribed(), null)

    /** At every return to the home screen, and when the phone's contacts change: a call may have expired; the contacts are looked up again only when there is something to show. */
    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) {
            store.purge()
            if (store.unseen.value.isNotEmpty() || store.history.value.isNotEmpty()) tick.update { it + 1 }
        }
    }

    /** "C'est vu": said at once, written after [UNDO_MS]. If the app is stopped meanwhile the call is simply shown again. */
    fun markSeen(item: MissedCallItem) {
        if (noted.value != null) return
        noted.value = item.copy(others = 0, noted = true)
        noting = viewModelScope.launch {
            delay(UNDO_MS)
            // "Annuler" goes away before anything is written: it can never be touched too late.
            dealtWith.value = item.call
            noted.value = null
            withContext(Dispatchers.IO) { store.markSeen(item.call.from, item.call.atMs) }
        }
    }

    /** "Annuler", just after "C'est vu". */
    fun undoSeen() {
        if (noted.value == null) return // too late: already being written
        noting?.cancel()
        noted.value = null
    }

    /** [contact] is being called from Simple, by the banner or by "Appeler": their missed calls are dealt with, by name or by number. */
    fun called(contact: Contact) {
        viewModelScope.launch(Dispatchers.IO) {
            store.placed(contact.name, contact.number)
            store.unseen.value.filter { contactOf(it.from)?.id == contact.id }.forEach { store.markSeen(it.from, it.atMs) }
        }
    }

    /** By number when the notification shows one, by name otherwise. The number to dial is always the one in the phone's contacts. */
    private fun contactOf(from: String): Contact? = try {
        val repo = ContactsRepository(app.contentResolver)
        val found = if (isDialable(from)) repo.ownerOf(from, country()) else repo.byName(from)
        found?.takeIf { isCallable(it.number) }?.let { it.copy(photoUri = ContactPhotoStore(app).uriFor(it.id) ?: it.photoUri) }
    } catch (e: RuntimeException) {
        null // no contacts permission, or the contacts do not answer: the name alone
    }

    /** To compare "06…" with "+33 6…". */
    private fun country(): String {
        val phone = app.getSystemService(TelephonyManager::class.java)
        return listOf(phone?.networkCountryIso, phone?.simCountryIso, Locale.getDefault().country).firstOrNull { !it.isNullOrBlank() }.orEmpty()
    }

    internal companion object {
        const val UNDO_MS = 8_000L
    }
}
