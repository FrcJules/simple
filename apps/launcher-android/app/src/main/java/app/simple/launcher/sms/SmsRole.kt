package app.simple.launcher.sms

import android.app.role.RoleManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Telephony

/** Whether we are the phone's default SMS app, and how to ask the person to make us one (ADR 0005). */
object SmsRole {
    /**
     * The role itself is asked, not `Telephony.Sms.getDefaultSmsPackage`: seen on a Galaxy S21 (Android 15), that one answers "nobody" for
     * an SMS app that does not also hold READ_CELL_BROADCASTS, and Simple then believed it had been refused.
     */
    fun isHeld(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = context.getSystemService(RoleManager::class.java)
            if (rm != null && rm.isRoleAvailable(RoleManager.ROLE_SMS)) return rm.isRoleHeld(RoleManager.ROLE_SMS)
        }
        return Telephony.Sms.getDefaultSmsPackage(context) == context.packageName
    }

    /** The phone's SMS app, to name it to the family; null when Android does not say. */
    fun currentApp(context: Context): String? = if (isHeld(context)) context.packageName else Telephony.Sms.getDefaultSmsPackage(context)

    /** The system screen that asks "Use Simple as your SMS app?"; null if this phone cannot do SMS. */
    fun requestIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT >= 29) {
            val rm = context.getSystemService(RoleManager::class.java) ?: return null
            if (!rm.isRoleAvailable(RoleManager.ROLE_SMS)) return null
            return rm.createRequestRoleIntent(RoleManager.ROLE_SMS)
        }
        return Intent(Telephony.Sms.Intents.ACTION_CHANGE_DEFAULT).putExtra(Telephony.Sms.Intents.EXTRA_PACKAGE_NAME, context.packageName)
    }
}
