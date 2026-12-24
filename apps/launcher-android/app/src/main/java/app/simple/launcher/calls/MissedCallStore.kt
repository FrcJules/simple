package app.simple.launcher.calls

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Somebody called and nobody answered. [from] is the name or number written in the phone app's notification. */
data class MissedCall(val from: String, val atMs: Long, val seen: Boolean = false) {
    /** Keeps the caller out of logs. */
    override fun toString() = "MissedCall(at=$atMs, seen=$seen)"
}

/** One line of "Derniers appels": a call missed, or one placed from Simple. [number]: the one dialled; null for a missed call. */
data class PastCall(val from: String, val atMs: Long, val placed: Boolean, val number: String? = null) {
    /** Keeps the person out of logs. */
    override fun toString() = "PastCall(at=$atMs, placed=$placed)"
}

/**
 * The missed calls to show on the home screen (ADR 0009): one entry per caller, the latest call, for [KEEP_MS] at most and never more
 * than [MAX_CALLERS]. Kept on the phone only, in the app's private storage, and erased with the messages.
 *
 * A call already seen is remembered until it expires, because phone apps post the same notification again (after a restart, when
 * another call comes): what was dealt with must not come back.
 */
class MissedCallStore internal constructor(private val prefs: SharedPreferences, private val clock: () -> Long = System::currentTimeMillis) {
    private var all: List<MissedCall> = read()
    private val _unseen = MutableStateFlow(all.filterNot { it.seen })
    private val _history = MutableStateFlow(readHistory())

    /** The calls Simple knows of, newest first (ADR 0013): [HISTORY_MS] and [MAX_HISTORY] at most. */
    val history: StateFlow<List<PastCall>> = _history.asStateFlow()

    init {
        purge()
    }

    /** Not dealt with yet, newest first. May hold calls that expired since the last change: see [isCurrent]. */
    val unseen: StateFlow<List<MissedCall>> = _unseen.asStateFlow()

    @Synchronized
    fun add(from: String, atMs: Long) {
        val name = from.trim()
        if (name.isEmpty()) return
        purge() // first: an expired entry must not decide what happens to a new call
        val at = minOf(atMs, clock()) // another app's clock never puts a call in the future
        val erasedAt = prefs.getLong(KEY_ERASED, 0)
        if (at <= erasedAt && erasedAt <= clock() + CLOCK_SLACK_MS) return // erased by the family, then posted again by the phone app
        // Before the banner's own rule, which keeps one call per person: the history has them all, in whatever order they are told.
        if (_history.value.none { !it.placed && sameCaller(it.from, name) && kotlin.math.abs(it.atMs - at) <= SAME_CALL_MS }) remember(PastCall(name, at, placed = false))
        val known = all.firstOrNull { sameCaller(it.from, name) }
        if (known != null && at <= known.atMs + SAME_CALL_MS) return
        save(all.filterNot { it === known } + MissedCall(name, at))
    }

    /** A call placed from Simple. */
    @Synchronized
    fun placed(name: String, number: String) = remember(PastCall(name.trim(), clock(), placed = true, number = number))

    private fun remember(call: PastCall) = saveHistory(_history.value + call)

    private fun isRemembered(call: PastCall) = clock() < CLOCK_IS_SET_MS || clock() - call.atMs in -CLOCK_SLACK_MS until HISTORY_MS

    private fun saveHistory(calls: List<PastCall>) {
        val kept = calls.filter(::isRemembered).sortedByDescending { it.atMs }.take(MAX_HISTORY)
        val json = JSONArray()
        kept.forEach { json.put(JSONObject().put("from", it.from).put("at", it.atMs).put("placed", it.placed).putOpt("number", it.number)) }
        prefs.edit().putString(KEY_HISTORY, json.toString()).commit()
        _history.value = kept
    }

    private fun readHistory(): List<PastCall> = try {
        val stored = prefs.getString(KEY_HISTORY, null)
        if (stored == null) all.map { PastCall(it.from, it.atMs, placed = false) } // first start with the history: the missed calls already known
        else JSONArray(stored).let { json -> (0 until json.length()).map { json.getJSONObject(it) } }
            .map { PastCall(it.getString("from"), it.getLong("at"), it.getBoolean("placed"), if (it.has("number")) it.getString("number") else null) }
    } catch (e: JSONException) {
        prefs.edit().remove(KEY_HISTORY).commit()
        emptyList()
    }

    /** "C'est vu", or the person was called back: their calls up to [atMs]. One that came later, while the screen was read, stays. */
    @Synchronized
    fun markSeen(from: String, atMs: Long) {
        fun dealtWith(c: MissedCall) = !c.seen && c.atMs <= atMs && sameCaller(c.from, from)
        if (all.none(::dealtWith)) return
        save(all.map { if (dealtWith(it)) it.copy(seen = true) else it })
    }

    /** Removes the expired calls from the phone's storage, not only from the screen. Writes nothing when there are none. */
    @Synchronized
    fun purge() {
        if (!all.all(::isKept)) save(all)
        if (!_history.value.all(::isRemembered)) saveHistory(_history.value)
    }

    /** Only the time of the erasing is kept, so that a call erased here does not return with the phone app's next notification. */
    @Synchronized
    fun clear() {
        prefs.edit().clear().putLong(KEY_ERASED, clock()).commit()
        all = emptyList()
        _unseen.value = emptyList()
        _history.value = emptyList()
    }

    /** A date in the future (the phone's clock was wrong) counts as expired: such a call would otherwise stay for as long as the error. */
    fun isCurrent(call: MissedCall) = clock() - call.atMs in -CLOCK_SLACK_MS until KEEP_MS

    /** Just started after an empty battery, the date not known yet, every call looks wrong: then nothing is thrown away. */
    private fun isKept(call: MissedCall) = clock() < CLOCK_IS_SET_MS || isCurrent(call)

    private fun save(calls: List<MissedCall>) {
        all = calls.filter(::isKept).sortedByDescending { it.atMs }.take(MAX_CALLERS)
        val json = JSONArray()
        all.forEach { json.put(JSONObject().put("from", it.from).put("at", it.atMs).put("seen", it.seen)) }
        prefs.edit().putString(KEY, json.toString()).commit()
        _unseen.value = all.filterNot { it.seen }
    }

    private fun read(): List<MissedCall> = try {
        val json = JSONArray(prefs.getString(KEY, null) ?: "[]")
        (0 until json.length()).map { json.getJSONObject(it) }.map { MissedCall(it.getString("from"), it.getLong("at"), it.getBoolean("seen")) }
    } catch (e: JSONException) {
        prefs.edit().remove(KEY).commit()
        emptyList() // unreadable: start again rather than keep the home screen from opening
    }

    private fun sameCaller(a: String, b: String) = a.trim().equals(b.trim(), ignoreCase = true)

    companion object {
        /** Under a week, so that a day's name ("mardi") says which day without a doubt. */
        const val KEEP_MS = 6 * 24 * 3600 * 1000L
        const val MAX_CALLERS = 20

        /** The history of calls: a month, and never an endless list. */
        const val HISTORY_MS = 30 * 24 * 3600 * 1000L
        const val MAX_HISTORY = 50

        /** Two notifications of one call (phone app and system) carry slightly different times. */
        const val SAME_CALL_MS = 5_000L

        /** A small correction of the phone's clock is not an error. */
        private const val CLOCK_SLACK_MS = 60_000L

        /** 1 December 2026, before this feature existed: a phone that says an earlier date has not been set yet. */
        private const val CLOCK_IS_SET_MS = 1_796_083_200_000L
        private const val KEY = "calls"
        private const val KEY_HISTORY = "history"
        private const val KEY_ERASED = "erased_at"

        @Volatile private var instance: MissedCallStore? = null

        internal fun replaceInstanceForTests(store: MissedCallStore?) {
            instance = store
        }

        /** Reads a file the first time: not from the main thread. */
        fun get(context: Context): MissedCallStore = instance ?: synchronized(this) {
            instance ?: MissedCallStore(context.applicationContext.getSharedPreferences("missed_calls", Context.MODE_PRIVATE)).also { instance = it }
        }
    }
}
