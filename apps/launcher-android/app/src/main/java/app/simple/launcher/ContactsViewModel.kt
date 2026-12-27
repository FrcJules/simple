package app.simple.launcher

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.simple.launcher.photos.ContactPhotoStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ContactsViewModel(app: Application) : AndroidViewModel(app) {
    private val _contacts = MutableStateFlow<List<Contact>>(emptyList())

    /** The people shown to the senior: the ones the family chose, or (if none chosen yet) the phone's starred contacts. */
    val contacts: StateFlow<List<Contact>> = _contacts.asStateFlow()

    private val _all = MutableStateFlow<List<Contact>>(emptyList())

    /** Every contact: the family's picker in the settings, and the "Général" tab of the call screen. Loaded on demand. */
    val allContacts: StateFlow<List<Contact>> = _all.asStateFlow()

    private val _allLoaded = MutableStateFlow(false)

    /** False until the full list was read once: "nobody matches" must not be said while it is still loading. */
    val allLoaded: StateFlow<Boolean> = _allLoaded.asStateFlow()

    private val _chosen = MutableStateFlow<Set<Long>>(emptySet())

    /** Ids chosen by the family. */
    val chosen: StateFlow<Set<Long>> = _chosen.asStateFlow()

    private val _helpers = MutableStateFlow<Set<Long>>(emptySet())

    /** Ids of the people to call with "À l'aide". */
    val helpers: StateFlow<Set<Long>> = _helpers.asStateFlow()

    private val _loaded = MutableStateFlow(false)

    /** False until the people were read once: "nobody" must not be concluded while they are still loading. */
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private var seenVersion = -1

    /** [refresh], but only when a contact, a photo or the family's choice changed since the last time. */
    fun refreshIfChanged() {
        if (seenVersion != PeopleChanges.version) refresh()
    }

    private var refreshing: Job? = null

    fun refresh() {
        seenVersion = PeopleChanges.version // before reading: a change that comes meanwhile is read next time
        refreshing?.cancel() // two readings never finish in the wrong order
        refreshing = viewModelScope.launch {
            val read = withContext(Dispatchers.IO) {
                try {
                    val photos = ContactPhotoStore(getApplication())
                    val repo = ContactsRepository(getApplication<Application>().contentResolver)
                    val ids = FavoritesStore(getApplication()).ids()
                    _helpers.value = FavoritesStore(getApplication()).helpers()
                    val list = if (ids.isNotEmpty()) repo.byIds(ids) else repo.starred()
                    if (repo.unavailable) null else list.map { c -> c.copy(photoUri = photos.uriFor(c.id) ?: c.photoUri) } to ids
                } catch (e: SecurityException) {
                    emptyList<Contact>() to emptySet() // permission refused: show the empty state, never a technical error
                } catch (e: RuntimeException) {
                    null // the contacts failed: the same as no answer
                }
            }
            if (read == null) {
                _loaded.value = true
                seenVersion = -1 // the contacts did not answer: keep the people already shown, and ask again next time
                return@launch
            }
            _contacts.value = read.first
            _chosen.value = read.second
            _loaded.value = true
        }
    }

    fun loadAll() {
        viewModelScope.launch {
            val list = withContext(Dispatchers.IO) {
                try {
                    val photos = ContactPhotoStore(getApplication())
                    ContactsRepository(getApplication<Application>().contentResolver).all().map { c -> c.copy(photoUri = photos.uriFor(c.id) ?: c.photoUri) }
                } catch (e: RuntimeException) {
                    emptyList() // permission refused, or the contacts do not answer
                }
            }
            _all.value = list
            _allLoaded.value = true
        }
    }

    /** Forgets the full list (kept only while the call screen needs it). */
    fun clearAll() {
        _all.value = emptyList()
        _allLoaded.value = false
    }

    fun toggleHelper(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            FavoritesStore(getApplication()).toggleHelper(id, _contacts.value.map { it.id }.toSet())
            refresh()
        }
    }

    /** The family shows or hides one person. */
    fun toggle(id: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            FavoritesStore(getApplication()).toggle(id)
            refresh()
        }
    }
}
