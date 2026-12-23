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
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** The reminder on the home screen, and "C'est fait" with a few seconds to take it back. */
class RemindersViewModel(private val app: Application) : AndroidViewModel(app) {
    private val store by lazy { ReminderStore.get(app) }
    private val _noted = MutableStateFlow<DueReminder?>(null)

    /** Just answered: "Annuler" is offered for a few seconds. */
    val noted: StateFlow<DueReminder?> = _noted.asStateFlow()
    private var noting: Job? = null

    /** One at a time, in order: "C'est fait" and its undo must not cross. */
    private val writes = Dispatchers.IO.limitedParallelism(1)

    /** What could still be shown today; the screen asks [ReminderTimes.due] every minute. */
    val reminders: StateFlow<List<Reminder>> = flow { emitAll(store.all) }.flowOn(Dispatchers.IO).stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    /** Android forgets the alarms of an app that was force-stopped, and may be late: brought up to date at every return. */
    fun refresh() {
        viewModelScope.launch(writes) { ReminderAlarms.update(app) }
    }

    /** Written at once: a phone switched off a second later must not ask again for something already taken. */
    fun done(due: DueReminder) {
        if (_noted.value != null) return
        _noted.value = due.copy(noted = true)
        viewModelScope.launch(writes) { ReminderAlarms.change(app) { it.done(due.reminder.id, due.day) } }
        noting = viewModelScope.launch {
            delay(UNDO_MS)
            _noted.value = null
        }
    }

    fun undo() {
        val due = _noted.value ?: return
        noting?.cancel()
        noting = viewModelScope.launch {
            withContext(writes) { ReminderAlarms.change(app) { it.undo(due.reminder.id, due.day) } }
            _noted.value = null // once it is due again: nothing else shows up in between
        }
    }

    internal companion object {
        const val UNDO_MS = 8_000L
    }
}
