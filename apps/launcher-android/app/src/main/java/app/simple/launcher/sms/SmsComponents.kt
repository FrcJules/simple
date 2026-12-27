package app.simple.launcher.sms

import app.simple.launcher.R
import android.content.Context
import app.simple.launcher.ContactsRepository
import app.simple.launcher.messages.MessageDiagnostics
import app.simple.launcher.messages.MessageStore

/** Wires the SMS pieces to the real system (receivers and services have no dependency injection). */
object SmsComponents {
    private fun nameFor(context: Context): (String) -> String? {
        val contacts = ContactsRepository(context.contentResolver)
        return { number -> contacts.byNumber(number)?.name }
    }

    fun inbox(context: Context): SmsInbox {
        val app = context.applicationContext
        val store = MessageStore.get(app)
        val notifier = MessageNotifier(app)
        return SmsInbox(
            gateway = TelephonyGateway(app.contentResolver),
            add = store::add,
            nameFor = nameFor(app),
            notify = notifier::notifyIncoming,
            rememberSim = store::rememberSim,
            unknownSender = app.getString(R.string.mms_unknown_sender),
        )
    }

    fun sender(context: Context): SmsSender {
        val app = context.applicationContext
        val store = MessageStore.get(app)
        return SmsSender(
            context = app,
            gateway = TelephonyGateway(app.contentResolver),
            addMessage = store::add,
            setStatus = store::setStatus,
            maySend = { SmsAccess.canSend(app) },
            transport = SmsManagerTransport(app),
            simFor = { simInUse(store.simOf(it)) },
        )
    }

    fun retry(context: Context): SmsRetry {
        val app = context.applicationContext
        val sender = sender(app)
        return SmsRetry(MessageStore.get(app), TelephonyGateway(app.contentResolver), sender::send)
    }

    fun progress(context: Context): SendProgress {
        val app = context.applicationContext
        val store = MessageStore.get(app)
        return SendProgress(store::status, store::setStatus, TelephonyGateway(app.contentResolver))
    }

    /**
     * Copies new system SMS into our history when we are NOT the default SMS app but may read them (direct mode). Starts from the last row
     * already copied; the very first run copies the whole history, all marked read. Returns how many messages were added.
     */
    fun syncNew(context: Context, allowFirstCopy: Boolean = true): Int {
        val app = context.applicationContext
        if (SmsRole.isHeld(app)) return 0 // as the default app, receivers keep the history up to date
        if (!SmsAccess.canRead(app)) {
            MessageDiagnostics.record(app, app.getString(R.string.diag_sms_no_permission))
            return 0
        }
        return syncLocked(app, allowFirstCopy = allowFirstCopy)
    }

    /** After the full history was copied in default-app mode: the marker moves, so leaving that mode later does not read everything again. */
    fun markHistoryCopied(context: Context) {
        syncLocked(context.applicationContext, onlyMarker = true)
    }

    // One sync at a time (opening the app, a notification, the settings): the marker only ever moves forward.
    private val syncLock = Any()

    private fun syncLocked(app: Context, onlyMarker: Boolean = false, allowFirstCopy: Boolean = true): Int = synchronized(syncLock) {
        MessageStore.get(app) // opened first: should its file be damaged, the marks read below are reset
        val profile = app.getSharedPreferences("profile", Context.MODE_PRIVATE)
        val last = profile.getLong("sms_synced_up_to", 0L)
        // "First copy" is its own flag: an empty inbox leaves the marker at 0, and the first SMS after that must still count as new.
        if (!profile.getBoolean("sms_twins_cleaned", false)) {
            // Once: SMS we sent that an earlier version also copied from the system's record of them.
            // Once, and only if it worked: a failure is tried again at the next sync instead of blocking it.
            runCatching { MessageStore.get(app).removeSmsTwins() }.onSuccess { removed ->
                profile.edit().putBoolean("sms_twins_cleaned", true).apply()
                if (removed > 0) MessageDiagnostics.record(app, app.getString(R.string.diag_sms_twins, removed))
            }
        }
        val firstDone = profile.getBoolean("sms_first_copy_done", false)
        if (!firstDone && !allowFirstCopy) {
            // A broadcast receiver has about ten seconds: the whole history is copied when the app is opened or from the settings.
            MessageDiagnostics.record(app, app.getString(R.string.diag_sms_first_later))
            return@synchronized 0
        }
        val result = importer(app).syncSince(last, keepReadFlag = firstDone)
        MessageDiagnostics.record(app, app.getString(if (firstDone) R.string.diag_sms_copied else R.string.diag_sms_copied_first, result.count))
        val edit = profile.edit().putBoolean("sms_first_copy_done", true)
        if (result.lastId > last) edit.putLong("sms_synced_up_to", result.lastId)
        edit.apply()
        if (onlyMarker) 0 else result.count
    }

    fun importer(context: Context): SmsHistoryImporter {
        val app = context.applicationContext
        val store = MessageStore.get(app)
        return SmsHistoryImporter(TelephonyGateway(app.contentResolver), store::addAll, nameFor(app), sentSince = store::sentSince, erasedAt = store::erasedAt, unknownSender = app.getString(R.string.mms_unknown_sender))
    }
}
