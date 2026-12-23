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

    /** Not dealt with yet, newest first. May hold calls that expired since the last change: see [isCurrent]. */
    val unseen: StateFlow<List<MissedCall>> = _unseen.asStateFlow()

    @Synchronized
    fun add(from: String, atMs: Long) {
        val name = from.trim()
        if (name.isEmpty()) return
        val at = minOf(atMs, clock()) // another app's clock never puts a call in the future
        val known = all.firstOrNull { sameCaller(it.from, name) }
        if (known != null && at <= known.atMs + SAME_CALL_MS) return
        save(all.filterNot { it === known } + MissedCall(name, at))
    }

    /** "C'est vu", or the person was called back. */
    @Synchronized
    fun markSeen(from: String) {
        if (all.none { sameCaller(it.from, from) && !it.seen }) return
        save(all.map { if (sameCaller(it.from, from)) it.copy(seen = true) else it })
    }

    @Synchronized
    fun clear() {
        prefs.edit().clear().commit()
        all = emptyList()
        _unseen.value = emptyList()
    }

    fun isCurrent(call: MissedCall) = clock() - call.atMs < KEEP_MS

    private fun save(calls: List<MissedCall>) {
        all = calls.filter(::isCurrent).sortedByDescending { it.atMs }.take(MAX_CALLERS)
        val json = JSONArray()
        all.forEach { json.put(JSONObject().put("from", it.from).put("at", it.atMs).put("seen", it.seen)) }
        prefs.edit().putString(KEY, json.toString()).commit()
        _unseen.value = all.filterNot { it.seen }
    }

    private fun read(): List<MissedCall> = try {
        val json = JSONArray(prefs.getString(KEY, null) ?: "[]")
        (0 until json.length()).map { json.getJSONObject(it) }.map { MissedCall(it.getString("from"), it.getLong("at"), it.getBoolean("seen")) }.filter(::isCurrent)
    } catch (e: JSONException) {
        emptyList() // unreadable: start again rather than keep the home screen from opening
    }

    private fun sameCaller(a: String, b: String) = a.trim().equals(b.trim(), ignoreCase = true)

    companion object {
        /** Under a week, so that a day's name ("mardi") says which day without a doubt. */
        const val KEEP_MS = 6 * 24 * 3600 * 1000L
        const val MAX_CALLERS = 20

        /** Two notifications of one call (phone app and system) carry slightly different times. */
        const val SAME_CALL_MS = 5_000L
        private const val KEY = "calls"

        @Volatile private var instance: MissedCallStore? = null

        /** Reads a file the first time: not from the main thread. */
        fun get(context: Context): MissedCallStore = instance ?: synchronized(this) {
            instance ?: MissedCallStore(context.applicationContext.getSharedPreferences("missed_calls", Context.MODE_PRIVATE)).also { instance = it }
        }
    }
}
