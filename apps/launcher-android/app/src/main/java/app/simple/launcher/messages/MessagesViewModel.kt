package app.simple.launcher.messages

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.simple.launcher.Contact
import app.simple.launcher.ContactsRepository
import app.simple.launcher.PeopleChanges
import app.simple.launcher.notifications.ReplyRegistry
import app.simple.launcher.photos.ContactPhotoStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** The messages as the screens show them. Everything that touches the disk or the contacts runs on [Dispatchers.IO]: the home screen waits for none of it. */
class MessagesViewModel(app: Application) : AndroidViewModel(app) {
    // Opening the database reads the recent messages: never from the main thread.
    private val store by lazy { MessageStore.get(app) }
    private val stored: Flow<List<StoredMessage>> = flow { emitAll(store.messages) }.flowOn(Dispatchers.IO)
    private val photos = ContactPhotoStore(app)

    /** Only touched by the single collector below, one list at a time. */
    private val faces = HashMap<String, Contact?>()
    private var facesTick = 0

    /** Bumped to look the faces up again. */
    private val refreshTick = MutableStateFlow(0)
    @Volatile private var seenVersion = -1

    private val _items = MutableStateFlow<List<MessageItem>>(emptyList())
    val items: StateFlow<List<MessageItem>> = _items.asStateFlow()

    private val _loaded = MutableStateFlow(false)

    /** False until the conversations were built once: an empty list before that does not mean "the conversation vanished". */
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    /** Number of messages not opened yet, shown as a badge on the home screen. */
    val unread: StateFlow<Int> = stored.map { store.unreadCount() }.flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.Eagerly, 0)

    init {
        // Rebuilt when messages change, when a WhatsApp conversation becomes (or stops being) answerable, and on refresh(). One list at a
        // time, in order: an older list can never overwrite a newer one.
        viewModelScope.launch {
            combine(stored, ReplyRegistry.available, refreshTick, ::Triple).conflate().map { (list, replyable, tick) ->
                if (tick != facesTick) {
                    faces.clear()
                    facesTick = tick
                }
                groupConversations(list, replyable, ::face)
            }.flowOn(Dispatchers.IO).collect {
                _items.value = it
                _loaded.value = true
            }
        }
    }

    /** Call after contacts or photos changed (permission granted, photo chosen). */
    fun refresh() {
        seenVersion = PeopleChanges.version
        refreshTick.update { it + 1 }
    }

    /** [refresh], but only when a contact or a photo changed since the last time. */
    fun refreshIfChanged() {
        if (seenVersion != PeopleChanges.version) refresh()
    }

    /** The conversation currently open, oldest message first; empty when none. */
    fun select(threadKey: String?) {
        selected.value = threadKey
    }

    fun markThreadRead(key: String) {
        viewModelScope.launch(Dispatchers.IO) { store.markThreadRead(key) }
    }

    private val selected = MutableStateFlow<String?>(null)

    val thread: StateFlow<List<StoredMessage>> = combine(selected, stored) { key, _ -> key }
        .map { key -> if (key == null) emptyList() else store.thread(key) }
        .flowOn(Dispatchers.IO)
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** The face of whoever wrote [m]: by number when the SMS carries one (an identity), by name otherwise (not an identity). */
    private fun face(m: StoredMessage): Contact? {
        val key = m.address ?: "name:${m.from}"
        if (key in faces) return faces[key]
        val repo = ContactsRepository(getApplication<Application>().contentResolver)
        var answered = true
        val found = try {
            val c = if (m.address != null) repo.byNumber(m.address) else repo.byName(m.from)
            c?.let { it.copy(photoUri = photos.uriFor(it.id) ?: it.photoUri) }
        } catch (e: SecurityException) {
            null // contacts permission not granted: show the initial instead
        } catch (e: RuntimeException) {
            answered = false // the contacts failed: the messages are shown all the same
            null
        }
        if (repo.unavailable || !answered) seenVersion = -1 else faces[key] = found // no answer is not "unknown": asked again next time
        return found
    }
}
