package app.simple.launcher

import android.content.Context

/**
 * The people the family chose to show (as photos) in "Appeler" and "Écrire". Kept inside the app, so it does not depend on the
 * phone's own "favourites" star, which many people cannot find. Only contact ids are stored, never names or numbers.
 */
class FavoritesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("favorites", Context.MODE_PRIVATE)

    fun ids(): Set<Long> = prefs.getStringSet("ids", emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()

    fun isChosen(id: Long) = id in ids()

    /** Adds the contact if absent, removes it if present. Returns whether it is now chosen. */
    fun toggle(id: Long): Boolean = synchronized(LOCK) {
        val next = ids().toMutableSet()
        val chosen = if (id in next) { next.remove(id); false } else { next.add(id); true }
        prefs.edit().putStringSet("ids", next.map { it.toString() }.toSet()).apply {
            // No longer shown: not kept either as somebody to call for help.
            if (!chosen) putStringSet("helpers", (helpers() - id).map { it.toString() }.toSet())
        }.commit()
        PeopleChanges.bump()
        chosen
    }

    /** The people offered by "À l'aide", chosen by the family among those shown. */
    fun helpers(): Set<Long> = prefs.getStringSet("helpers", emptySet()).orEmpty().mapNotNull { it.toLongOrNull() }.toSet()

    /** Adds or removes a person to call for help. False (and nothing changes) when there are already [MAX_HELPERS]; [shown]: those no longer shown do not count. */
    fun toggleHelper(id: Long, shown: Set<Long>): Boolean = synchronized(LOCK) {
        val current = helpers() intersect (shown + id)
        val next = if (id in current) current - id else current + id
        if (next.size > MAX_HELPERS) return@synchronized false
        prefs.edit().putStringSet("helpers", next.map { it.toString() }.toSet()).commit()
        PeopleChanges.bump()
        true
    }

    fun clear() = synchronized(LOCK) {
        prefs.edit().remove("ids").remove("helpers").commit()
        PeopleChanges.bump()
    }

    companion object {
        /** Shared: every caller makes its own instance, and two quick choices must not overwrite each other. */
        private val LOCK = Any()

        /** Three faces fit one screen in large, and choosing among more takes too long when something is wrong. */
        const val MAX_HELPERS = 3

        /** Who "À l'aide" shows: the family's choice, otherwise the first people of "Appeler", so that the tile is never a dead end. */
        fun toCall(people: List<Contact>, helpers: Set<Long>): List<Contact> =
            people.filter { isDialable(it.number) }.let { all -> all.filter { it.id in helpers }.ifEmpty { all } }.take(MAX_HELPERS)
    }
}
