package app.simple.launcher.mms

import app.simple.launcher.sms.simInUse
import app.simple.launcher.sms.SmsRole
import android.content.Context
import app.simple.launcher.ContactsRepository
import app.simple.launcher.R
import app.simple.launcher.messages.MessageStore
import app.simple.launcher.sms.MessageNotifier

/** Wires the MMS pieces to the real system (receivers have no dependency injection). */
object MmsComponents {
    fun sender(context: Context): MmsSender {
        val app = context.applicationContext
        return MmsSender(
            context = app,
            store = MessageStore.get(app),
            files = MmsFiles(app),
            transport = SmsManagerMmsTransport(app),
            compress = { uri -> PhotoCompressor.compress(app, uri) },
            isDefaultApp = { SmsRole.isHeld(app) },
            simFor = { simInUse(MessageStore.get(app).simOf(it)) },
        )
    }

    fun inbox(context: Context): MmsInbox {
        val app = context.applicationContext
        val contacts = ContactsRepository(app.contentResolver)
        val notifier = MessageNotifier(app)
        return MmsInbox(
            context = app,
            store = MessageStore.get(app),
            files = MmsFiles(app),
            transport = SmsManagerMmsTransport(app),
            nameFor = { number -> contacts.byNumber(number)?.name },
            notify = notifier::notifyIncoming,
            unknownSender = app.getString(R.string.mms_unknown_sender),
            notShown = app.getString(R.string.mms_not_shown),
            imageOk = ::decodesSafely,
        )
    }

    /** The picture must decode, and not be a tiny file that expands to hundreds of millions of pixels. */
    private fun decodesSafely(image: ReceivedImage): Boolean {
        val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
        android.graphics.BitmapFactory.decodeByteArray(image.bytes, 0, image.bytes.size, o)
        return o.outWidth > 0 && o.outHeight > 0 && o.outWidth.toLong() * o.outHeight <= MAX_PIXELS
    }

    private const val MAX_PIXELS = 50_000_000L
}
