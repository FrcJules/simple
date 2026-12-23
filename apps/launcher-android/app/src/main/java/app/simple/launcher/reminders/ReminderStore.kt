package app.simple.launcher.reminders

import android.content.Context
import android.content.SharedPreferences
import app.simple.launcher.messages.TextSafety
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.util.UUID

/** The family's daily reminders, on the phone only, in the app's private storage. */
class ReminderStore internal constructor(private val prefs: SharedPreferences, private val clock: () -> Long = System::currentTimeMillis) {
    private val _all = MutableStateFlow(read())
    val all: StateFlow<List<Reminder>> = _all.asStateFlow()

    /** False when there is nothing to say or no room left. */
    @Synchronized
    fun add(label: String, minute: Int): Boolean {
        val clean = TextSafety.clean(label).replace(Regex("\\s+"), " ").trim().take(MAX_LABEL)
        if (clean.isEmpty() || minute !in 0 until 24 * 60 || _all.value.size >= MAX) return false
        save(_all.value + Reminder(UUID.randomUUID().toString(), clean, minute, clock()))
        return true
    }

    @Synchronized
    fun remove(id: String) = save(_all.value.filterNot { it.id == id })

    @Synchronized
    fun clear() = save(emptyList())

    /** "C'est fait" for that day. Only that the day was answered is kept, and only the last one: no history of what was done or not. */
    @Synchronized
    fun done(id: String, day: Long) = save(_all.value.map { if (it.id == id) it.copy(doneDay = day) else it })

    /** "Annuler", just after "C'est fait". */
    @Synchronized
    fun undo(id: String, day: Long) = save(_all.value.map { if (it.id == id && it.doneDay == day) it.copy(doneDay = day - 1) else it })

    private fun save(list: List<Reminder>) {
        val sorted = list.sortedBy { it.minute }
        val json = JSONArray()
        sorted.forEach { json.put(JSONObject().put("id", it.id).put("label", it.label).put("minute", it.minute).put("since", it.sinceMs).put("done", it.doneDay)) }
        prefs.edit().putString(KEY, json.toString()).commit()
        _all.value = sorted
    }

    private fun read(): List<Reminder> = try {
        val json = JSONArray(prefs.getString(KEY, null) ?: "[]")
        (0 until json.length()).map { json.getJSONObject(it) }.map { Reminder(it.getString("id"), it.getString("label"), it.getInt("minute"), it.getLong("since"), it.getLong("done")) }
    } catch (e: JSONException) {
        emptyList() // unreadable: the home screen must open all the same
    }

    companion object {
        const val MAX = 6
        const val MAX_LABEL = 32 // read whole on the smallest screen
        private const val KEY = "reminders"

        @Volatile private var instance: ReminderStore? = null

        internal fun replaceInstanceForTests(store: ReminderStore?) {
            instance = store
        }

        /** Reads a file the first time: not from the main thread. */
        fun get(context: Context): ReminderStore = instance ?: synchronized(this) {
            instance ?: ReminderStore(context.applicationContext.getSharedPreferences("reminders", Context.MODE_PRIVATE)).also { instance = it }
        }
    }
}
