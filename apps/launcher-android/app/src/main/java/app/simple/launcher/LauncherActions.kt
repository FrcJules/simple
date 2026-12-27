package app.simple.launcher

import java.util.Locale
import android.telephony.TelephonyManager
import android.telephony.PhoneNumberUtils
import android.provider.CallLog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import android.widget.Toast

/** System intents behind the home tiles. Failures show a friendly message, never a crash. */
object LauncherActions {
    fun camera(c: Context) = launch(c, Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA))

    fun gallery(c: Context) =
        launch(c, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_GALLERY))

    fun messages(c: Context) =
        launch(c, Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_MESSAGING))

    /** [direct] = true places the call immediately (needs CALL_PHONE); otherwise opens the dialer. */
    fun call(c: Context, number: String, direct: Boolean) {
        if (!isCallable(number)) {
            Toast.makeText(c, R.string.number_invalid, Toast.LENGTH_LONG).show()
            return
        }
        val uri = Uri.parse(telUri(number))
        try {
            c.startActivity(Intent(if (direct) Intent.ACTION_CALL else Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: SecurityException) {
            launch(c, Intent(Intent.ACTION_DIAL, uri)) // permission revoked: fall back to the dialer
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(c, R.string.app_missing, Toast.LENGTH_LONG).show()
        }
    }

    /** The phone's own list of calls: Simple may not read it (ADR 0002), but may open it. */
    fun callLog(c: Context) = launch(c, Intent(Intent.ACTION_VIEW).setType(CallLog.Calls.CONTENT_TYPE))

    /** WhatsApp, on the conversation with [number] when there is one, otherwise on its first screen. False when it is not installed. */
    fun whatsApp(c: Context, number: String?): Boolean {
        val app = listOf("com.whatsapp", "com.whatsapp.w4b").firstOrNull { c.packageManager.getLaunchIntentForPackage(it) != null } ?: return false
        val international = number?.let { PhoneNumberUtils.formatNumberToE164(it, country(c)) }?.removePrefix("+")
        val chat = international?.let { Intent(Intent.ACTION_VIEW, Uri.parse("whatsapp://send?phone=$it")).setPackage(app) }
        for (intent in listOfNotNull(chat, c.packageManager.getLaunchIntentForPackage(app))) {
            try {
                c.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return true
            } catch (e: ActivityNotFoundException) {
                continue
            } catch (e: SecurityException) {
                continue
            }
        }
        return false
    }

    internal fun country(c: Context): String {
        val phone = c.getSystemService(TelephonyManager::class.java)
        return listOf(phone?.simCountryIso, phone?.networkCountryIso, Locale.getDefault().country).firstOrNull { !it.isNullOrBlank() }.orEmpty().uppercase(Locale.ROOT)
    }

    /** Opens the messaging app on a draft: Play does not allow us to send SMS ourselves (ADR 0002). */
    fun smsDraft(c: Context, number: String, text: String) {
        if (!isDialable(number)) {
            Toast.makeText(c, R.string.number_invalid, Toast.LENGTH_LONG).show()
            return
        }
        launch(c, Intent(Intent.ACTION_SENDTO, Uri.parse(smsUri(number))).putExtra("sms_body", text))
    }

    private fun launch(c: Context, intent: Intent) {
        try {
            c.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            Toast.makeText(c, R.string.app_missing, Toast.LENGTH_LONG).show()
        } catch (e: SecurityException) {
            Toast.makeText(c, R.string.app_missing, Toast.LENGTH_LONG).show()
        }
    }
}
