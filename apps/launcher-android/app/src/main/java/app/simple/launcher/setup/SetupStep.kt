package app.simple.launcher.setup

import android.Manifest
import android.content.Context
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.os.Build
import androidx.annotation.StringRes
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import app.simple.launcher.HomeRole
import app.simple.launcher.R
import app.simple.launcher.sms.SmsRole

/** What Android must be asked once on a new phone, in the order it is asked (ADR 0013). The family code is not one of them: it is optional. */
enum class SetupStep(@StringRes val label: Int, @StringRes val help: Int) {
    HOME(R.string.step_home, R.string.step_home_help),
    SMS(R.string.step_sms, R.string.step_sms_help),
    PEOPLE(R.string.step_contacts, R.string.step_contacts_help),
    ACCESS(R.string.step_messages, R.string.step_messages_help);

    fun isDone(context: Context): Boolean = when (this) {
        HOME -> HomeRole.isHeld(context)
        SMS -> SmsRole.isHeld(context)
        PEOPLE -> peoplePermissions.all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }
        ACCESS -> NotificationManagerCompat.getEnabledListenerPackages(context).contains(context.packageName)
    }

    companion object {
        /** See the family, call them, and announce their messages (which Android asks for since version 13). */
        val peoplePermissions: List<String> = listOf(Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE) +
            if (Build.VERSION.SDK_INT >= 33) listOf(Manifest.permission.POST_NOTIFICATIONS) else emptyList()

        /** Every step this phone can do (a tablet without SMS has no SMS app to choose), and whether it is done. */
        fun states(context: Context): Map<SetupStep, Boolean> =
            entries.filter { it != SMS || SmsRole.requestIntent(context) != null }.associateWith { it.isDone(context) }

        /** What to ask now: the first thing missing that was not just refused, otherwise the first thing missing. */
        fun next(states: Map<SetupStep, Boolean>, refused: Set<SetupStep> = emptySet()): SetupStep? {
            val missing = states.filterValues { !it }.keys
            return missing.firstOrNull { it !in refused } ?: missing.firstOrNull()
        }

        /**
         * Installed from a file on Android 13 or later: Android then greys out the notification access (and, since Android 15, the SMS app)
         * until "restricted settings" are allowed by hand.
         */
        fun restricted(context: Context): Boolean = Build.VERSION.SDK_INT >= 33 && try {
            context.packageManager.getInstallSourceInfo(context.packageName).packageSource in
                setOf(PackageInstaller.PACKAGE_SOURCE_LOCAL_FILE, PackageInstaller.PACKAGE_SOURCE_DOWNLOADED_FILE)
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }
}
