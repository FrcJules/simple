package app.simple.launcher

import android.content.Context

/** The first name shown on the home screen, set by the family in "Réglages famille" (nothing personal lives in the code). */
class ProfileStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("profile", Context.MODE_PRIVATE)

    fun name(): String = prefs.getString("name", "").orEmpty()

    /** Whether the system contacts dialog was already shown (it may never show again after a refusal). */
    fun contactsAsked(): Boolean = prefs.getBoolean("contacts_asked", false)

    fun markContactsAsked() {
        prefs.edit().putBoolean("contacts_asked", true).apply()
    }

    /** The person (or family) said "Plus tard" to making Simple the SMS app: do not ask again by surprise. */
    fun smsRoleDeclined(): Boolean = prefs.getBoolean(SMS_REFUSED, false)

    fun setSmsRoleDeclined(declined: Boolean) {
        prefs.edit().putBoolean(SMS_REFUSED, declined).apply()
    }

    /** The first-start guide (home app, contacts, messages) was already shown: it is not shown again by surprise. */
    fun firstStepsShown(): Boolean = prefs.getBoolean("first_steps_shown", false)

    fun markFirstStepsShown() {
        prefs.edit().putBoolean("first_steps_shown", true).apply()
    }

    /** The phone's old SMS were copied into our history. */
    fun smsImported(): Boolean = prefs.getBoolean("sms_imported", false)

    fun markSmsImported() {
        prefs.edit().putBoolean("sms_imported", true).apply()
    }

    /** Sounds and vibrations after sending, on failure, and "J'appelle …" aloud. On by default; the family can switch them off. */
    fun feedbackEnabled(): Boolean = prefs.getBoolean("feedback", true)

    fun setFeedbackEnabled(enabled: Boolean) {
        prefs.edit().putBoolean("feedback", enabled).apply()
    }

    /**
     * The "pour la famille" button on the home screen is offered for [SETUP_WINDOW_MS] after it first appears, and only while something
     * is missing: afterwards the steps are still in "Réglages famille", but no longer on Jean-Pierre's home screen.
     */
    fun setupHintVisible(now: Long, allDone: Boolean): Boolean {
        if (allDone) return false
        val first = prefs.getLong("setup_hint_first", 0L).takeIf { it > 0 } ?: now.also { prefs.edit().putLong("setup_hint_first", it).apply() }
        return now - first in 0..SETUP_WINDOW_MS
    }

    fun saveName(name: String) {
        prefs.edit().putString("name", name.trim().take(40)).apply()
    }

    private companion object {
        /** A new name in v0.4: before it, a "no" given by Android itself, without any question, was remembered as the family's. */
        const val SMS_REFUSED = "sms_role_refused"
        const val SETUP_WINDOW_MS = 30 * 60 * 1000L
    }
}
