package app.simple.launcher.reminders

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** The reminder on the home screen, and "C'est fait" with a few seconds to take it back. */
class RemindersViewModel(private val app: Application) : AndroidViewModel(app) {
    private val store by lazy { ReminderStore.get(app) }
    private val _noted = MutableStateFlow<DueReminder?>(null)

    /** Just answered, not written yet. */
    val noted: StateFlow<DueReminder?> = _noted.asStateFlow()

    /** Answered and being written: hidden at once. */
    private val answered = MutableStateFlow<DueReminder?>(null)
    private var noting: Job? = null

    /** What could still be shown today; the screen asks [ReminderTimes.due] every minute. */
    val reminders: StateFlow<List<Reminder>> = combine(flow { emitAll(store.all) }.flowOn(Dispatchers.IO), answered) { all, a ->
        if (a == null) all else all.map { if (it.id == a.reminder.id) it.copy(doneDay = maxOf(it.doneDay, a.day)) else it }
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Android forgets the alarms of an app that was force-stopped: planned again at every return. */
    fun refresh() {
        viewModelScope.launch(Dispatchers.IO) { ReminderAlarms.schedule(app) }
    }

    fun done(due: DueReminder) {
        if (_noted.value != null) return
        _noted.value = due.copy(noted = true)
        noting = viewModelScope.launch {
            delay(UNDO_MS)
            answered.value = due // together with the next line, on the main thread: "Annuler" can never be touched too late
            _noted.value = null
            launch(Dispatchers.IO) {
                store.done(due.reminder.id, due.day)
                ReminderAlarms.silence(app, due.reminder.id)
                ReminderAlarms.schedule(app)
            }
        }
    }

    fun undo() {
        if (_noted.value == null) return
        noting?.cancel()
        _noted.value = null
    }

    internal companion object {
        const val UNDO_MS = 8_000L
    }
}
