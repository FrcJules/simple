package app.simple.launcher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import app.simple.launcher.calls.PastCallItem
import app.simple.launcher.calls.PastCall
import app.simple.launcher.setup.SetupStep
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Sms
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.simple.launcher.Contact
import app.simple.launcher.R
import app.simple.launcher.calls.MissedCall
import app.simple.launcher.calls.MissedCallItem
import app.simple.launcher.phone.Unreachable
import app.simple.launcher.reminders.DueReminder
import app.simple.launcher.reminders.Reminder
import app.simple.launcher.config.HomeConfig
import app.simple.launcher.config.TileAction
import app.simple.launcher.config.TileEditing
import app.simple.launcher.config.UiConfig
import app.simple.launcher.config.ParseResult
import app.simple.launcher.config.ThemePreset
import app.simple.launcher.config.UiConfigParser
import app.simple.launcher.messages.MessageItem
import app.simple.launcher.messages.MessageStatus
import app.simple.launcher.messages.StoredMessage
import app.simple.launcher.notifications.Channel
import com.github.takahirom.roborazzi.captureRoboImage
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders every senior-facing screen on the JVM, on a regular phone, a small phone and with the system font at 200 %,
 * so a change can be looked at without an emulator.
 * Images: `gradle :app:recordRoborazziDebug` → `app/build/outputs/roborazzi/<screen>_<variant>.png` (see docs/testing.md).
 * Without the record task the screens are still composed, so a crash in any of them fails the build.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = PHONE)
class ScreenshotsTest {
    private val now = 1_800_000_000_000L
    private val marie = Contact(1, "Marie", "0600000001", null)
    private val jules = Contact(2, "Jules", "0600000002", null)
    private val longName = Contact(3, "Marie-Christine de La Rochefoucauld", "0600000003", null)

    private fun message(id: String, text: String, ageMin: Long, outgoing: Boolean = false, status: MessageStatus? = null) =
        StoredMessage(id, "Marie", Channel.SMS, text, now - ageMin * 60_000, read = true, outgoing = outgoing, address = "0600000001")
            .let { if (status != null) it.copy(status = status) else it }

    private val items = listOf(
        MessageItem(StoredMessage("1", "Marie", Channel.SMS, "Bonjour papa, je passe demain après-midi avec les enfants.", now - 20 * 60_000, false, address = "0600000001"), marie, unread = 1),
        MessageItem(StoredMessage("2", "Numéro inconnu", Channel.SMS, "Votre colis arrive.", now - 180 * 60_000, true, address = null), null, unread = 0),
    )

    /** Captures [content] once per variant. */
    private fun shoot(name: String, content: @Composable () -> Unit) {
        for ((variant, qualifiers, fontScale) in VARIANTS) {
            RuntimeEnvironment.setQualifiers(qualifiers)
            RuntimeEnvironment.setFontScale(fontScale)
            try {
                captureRoboImage("build/outputs/roborazzi/${name}_$variant.png") { content() }
            } finally {
                RuntimeEnvironment.setFontScale(1f)
            }
        }
    }

    @Test fun home() = shoot("01_home") { HomeScreen(seniorName = "Jean-Pierre") }

    @Test fun homeWithUnreadMessages() = shoot("02_home_badge") { HomeScreen(seniorName = "Jean-Pierre", unreadMessages = 2) }

    private val missedMarie = MissedCallItem(MissedCall("Marie", now - 40 * 60_000), marie)

    @Test fun homeMissedCall() = shoot("05_home_missed_call") {
        HomeScreen(seniorName = "Jean-Pierre", unreadMessages = 2, status = HomeStatus("09:00", "Vendredi 15 janvier", 80, false), missedCall = missedMarie, nowMs = now)
    }

    @Test fun missedCallOpened() = shoot("08_missed_call_opened") { SimpleTheme { MissedCallCard(missedMarie.copy(others = 2), now, {}, {}, {}) } }

    @Test fun homeMissedCallNoted() = shoot("09_home_missed_noted") {
        HomeScreen(seniorName = "Jean-Pierre", unreadMessages = 2, status = HomeStatus("09:00", "Vendredi 15 janvier", 80, false), missedCall = missedMarie.copy(noted = true), nowMs = now)
    }

    @Test fun homeMissedCallDark() = shoot("05_home_missed_call_dark") {
        CompositionLocalProvider(LocalThemeConfig provides ThemePreset.SOFT_DARK.theme) {
            HomeScreen(seniorName = "Jean-Pierre", status = HomeStatus("09:00", "Vendredi 15 janvier", 80, false), missedCall = missedMarie.copy(others = 1), nowMs = now)
        }
    }

    /** No "Rappeler" for somebody the phone does not know. */
    @Test fun homeMissedCallUnknown() = shoot("06_home_missed_unknown") {
        HomeScreen(
            seniorName = "Jean-Pierre", status = HomeStatus("09:00", "Vendredi 15 janvier", 80, false),
            missedCall = MissedCallItem(MissedCall("01 23 45 67 89", now - 30 * 3_600_000L), null), nowMs = now,
        )
    }

    @Test fun homeMissedCallEightTiles() {
        val tiles = (1..8).joinToString(",") { """{"id":"t$it","action":"call"}""" }
        val config = (UiConfigParser.parse("""{"schemaVersion":1,"home":{"columns":2,"tiles":[$tiles]}}""") as ParseResult.Ok).config
        shoot("07_home_missed_8_tiles") {
            HomeScreen(seniorName = "Jean-Pierre", config = config, status = HomeStatus("09:00", "Vendredi 15 janvier", 15, false), missedCall = MissedCallItem(MissedCall("x", now - 3 * 24 * 3_600_000L), longName), nowMs = now)
        }
    }

    @Test fun homeMuted() = shoot("0a_home_muted") {
        HomeScreen(seniorName = "Jean-Pierre", unreadMessages = 2, status = HomeStatus("09:00", "Vendredi 15 janvier", 80, false), unreachable = Unreachable.MUTED)
    }

    @Test fun homeAirplane() = shoot("0b_home_airplane") {
        HomeScreen(seniorName = "Jean-Pierre", status = HomeStatus("09:00", "Vendredi 15 janvier", 15, false), unreachable = Unreachable.AIRPLANE)
    }

    @Test fun homeSoundBack() = shoot("0a_home_sound_back") {
        HomeScreen(seniorName = "Jean-Pierre", status = HomeStatus("09:00", "Vendredi 15 janvier", 80, false), unreachable = Unreachable.SOUND_BACK)
    }

    @Test fun homeSilencedDark() = shoot("0a_home_silenced_dark") {
        CompositionLocalProvider(LocalThemeConfig provides ThemePreset.SOFT_DARK.theme) {
            HomeScreen(seniorName = "Jean-Pierre", status = HomeStatus("09:00", "Vendredi 15 janvier", 80, false), unreachable = Unreachable.SILENCED)
        }
    }

    /** The least room there is: eight tiles, a low battery and the longest banner. */
    @Test fun homeAirplaneEightTiles() {
        val tiles = (1..8).joinToString(",") { """{"id":"t$it","action":"call"}""" }
        val config = (UiConfigParser.parse("""{"schemaVersion":1,"home":{"columns":2,"tiles":[$tiles]}}""") as ParseResult.Ok).config
        shoot("0b_home_airplane_8_tiles") {
            HomeScreen(seniorName = "Jean-Pierre", config = config, status = HomeStatus("09:00", "Vendredi 15 janvier", 15, false), unreachable = Unreachable.AIRPLANE)
        }
    }

    @Test fun repairAirplane() = shoot("0b_repair_airplane") { RepairScreen(Unreachable.AIRPLANE, R.string.airplane_step, onOpen = {}, onBack = {}) }

    @Test fun repairSilenced() = shoot("0b_repair_silenced") { RepairScreen(Unreachable.SILENCED, R.string.silent_step, onOpen = {}, onBack = {}) }

    @Test fun repairAirplaneSamsung() = shoot("0b_repair_airplane_samsung") { RepairScreen(Unreachable.AIRPLANE, R.string.airplane_step_samsung, onOpen = {}, onBack = {}) }

    @Test fun repairSilencedSamsung() = shoot("0b_repair_silenced_samsung") { RepairScreen(Unreachable.SILENCED, R.string.silent_step_samsung, onOpen = {}, onBack = {}) }

    @Test fun conversationSpeaking() = shoot("29_conversation_speaking") {
        ConversationScreen(items[0], listOf(items[0].message), now, canDictate = true, notice = null, onListen = {}, onReply = {}, onBack = {}, speaking = true)
    }

    @Test fun help() = shoot("13_help") { HelpScreen(listOf(marie, jules, longName), onCall = {}, onBack = {}) }

    @Test fun homeWithHelp() {
        val tiles = TileEditing.addBuiltIn(HomeConfig.Default.tiles, TileAction.HELP)
        shoot("14_home_help") { HomeScreen(seniorName = "Jean-Pierre", config = UiConfig.Default.copy(home = HomeConfig(2, tiles)), status = HomeStatus("09:00", "Vendredi 15 janvier", 80, false)) }
    }

    @Test fun homeReminder() = shoot("0c_home_reminder") {
        HomeScreen(seniorName = "Jean-Pierre", unreadMessages = 2, status = HomeStatus("08:05", "Vendredi 15 janvier", 80, false), reminder = DueReminder(Reminder("a", "Médicaments du matin", 480, 0), 1))
    }

    @Test fun homeReminderNoted() = shoot("0c_home_reminder_noted") {
        HomeScreen(seniorName = "Jean-Pierre", status = HomeStatus("08:05", "Vendredi 15 janvier", 80, false), reminder = DueReminder(Reminder("a", "Médicaments du matin", 480, 0), 1, noted = true))
    }

    /** The longest words the family can write, on a muted phone. */
    @Test fun homeReminderLong() = shoot("0c_home_reminder_long") {
        HomeScreen(seniorName = "Jean-Pierre", status = HomeStatus("08:05", "Vendredi 15 janvier", 15, false), unreachable = Unreachable.MUTED, reminder = DueReminder(Reminder("a", "Arroser les plantes du balcon Sud", 480, 0), 1))
    }

    @Test fun remindersSettings() = shoot("53_reminders_settings") {
        SimpleTheme { RemindersEditor(listOf(Reminder("a", "Médicaments du matin", 480, 0)), canNotify = false, onAllowNotifications = {}, onAdd = { _, _ -> }, removeButton = {}) }
    }

    @Test fun reminderTime() = shoot("53_reminder_time") { SimpleTheme { TimeCard(8 * 60 + 30, onChosen = {}, onCancel = {}) } }

    @Test fun conversationLong() {
        val thread = (1..12).map { message("m$it", "Message numéro $it : je passe demain après-midi avec les enfants.", 100L - it, outgoing = it % 3 == 0) }
        shoot("28_conversation_long") { ConversationScreen(items[0], thread, now, canDictate = true, notice = null, onListen = {}, onReply = {}, onBack = {}, onSendPhoto = {}) }
    }

    @Test fun homeCustomConfig() {
        val json = """{"schemaVersion":1,"home":{"columns":1,"tiles":[
            {"id":"a","action":"call","label":"Téléphoner","icon":"person"},{"id":"b","action":"camera"}]}}"""
        val config = (UiConfigParser.parse(json) as ParseResult.Ok).config
        shoot("03_home_custom_config") { HomeScreen(seniorName = "Jean-Pierre", config = config) }
    }

    /** The home screen in each ready-made palette (the family picks one in Réglages famille → Couleurs). */
    @Test fun homeInEveryPreset() {
        for (p in ThemePreset.entries) {
            shoot("04_home_preset_${p.name.lowercase()}") {
                CompositionLocalProvider(LocalThemeConfig provides p.theme) { HomeScreen(seniorName = "Jean-Pierre", unreadMessages = 2) }
            }
        }
    }

    @Test fun callList() = shoot("10_call_list") { CallScreen(favorites = listOf(marie, jules, longName), all = listOf(marie, jules, longName), onBack = {}, onHistory = {}, onCall = {}) }

    @Test fun callEmpty() = shoot("11_call_empty") { CallScreen(favorites = emptyList(), all = emptyList(), onBack = {}, onCall = {}) }

    @Test fun calling() = shoot("12_calling") { CallingScreen(marie, onCancel = {}, onLaunch = {}) }

    @Test fun messagesList() = shoot("20_messages_list") { MessagesScreen(items, now, onOpen = {}, onWrite = {}, onBack = {}) }

    /** More than fits: the arrows under the list; and a message that did not leave says so here already. */
    @Test fun messagesListLong() = shoot("20_messages_list_long") {
        val failed = MessageItem(StoredMessage("0", "Jules", Channel.SMS, "À demain", now - 60_000, true, outgoing = true, address = "0600000002", status = MessageStatus.FAILED), jules)
        val others = List(6) { MessageItem(StoredMessage("o$it", "Personne $it", Channel.SMS, "Bonjour", now - (it + 5) * 3_600_000L, true, address = "060000010$it"), null) }
        MessagesScreen(listOf(failed) + items + others, now, onOpen = {}, onWrite = {}, onBack = {})
    }

    @Test fun messagesEmpty() = shoot("21_messages_empty") { MessagesScreen(emptyList(), now, onOpen = {}, onWrite = {}, onBack = {}) }

    @Test fun conversation() {
        val thread = listOf(
            message("a", "Bonjour papa", 30),
            message("b", "Bonjour ma chérie", 25, outgoing = true, status = MessageStatus.DELIVERED),
            message("c", "À demain", 5, outgoing = true, status = MessageStatus.FAILED),
        )
        shoot("22_conversation") { ConversationScreen(items[0], thread, now, canDictate = true, notice = null, onListen = {}, onReply = {}, onBack = {}) }
    }

    @Test fun conversationWithNotice() = shoot("23_conversation_notice") {
        ConversationScreen(items[0], listOf(items[0].message), now, canDictate = true, notice = "Je n'ai rien entendu. Touchez « Répondre » pour réessayer.", onListen = {}, onReply = {}, onBack = {})
    }

    @Test fun replyConfirm() = shoot("24_reply_confirm") {
        ReplyConfirmScreen(items[0], "Oui, venez à 15 heures, je vous attends avec le goûter.", onListen = {}, onSend = {}, onRedo = {}, onCancel = {})
    }

    /** For the Play listing: a short exchange that fits on one screen, as the default SMS app sends it (directSend). */
    @Test fun conversationShort() {
        val thread = listOf(
            message("a", "Bonjour papa, je passe demain après-midi avec les enfants.", 40),
            message("b", "Avec plaisir, je vous attends !", 30, outgoing = true, status = MessageStatus.DELIVERED),
        )
        shoot("26_conversation_short") { ConversationScreen(items[0], thread, now, canDictate = true, notice = null, onListen = {}, onReply = {}, onBack = {}) }
    }

    @Test fun replyDirect() = shoot("27_reply_direct") {
        ReplyConfirmScreen(items[0], "Oui, venez à 15 heures, je vous attends avec le goûter.", onListen = {}, onSend = {}, onRedo = {}, onCancel = {}, directSend = true)
    }

    @Test fun pickRecipient() = shoot("25_pick_recipient") { PickContactScreen(R.string.write_to_title, listOf(marie, jules), listOf(marie, jules), onPick = {}, onBack = {}) }

    @Test fun photoChoice() = shoot("30_photo_choice") { PhotoChoiceScreen(marie, known = true, canTakePhoto = true, notice = null, onTake = {}, onPick = {}, onBack = {}) }

    @Test fun permissionRationale() = shoot("40_rationale") { PermissionRationaleScreen(onContinue = {}, onLater = {}) }

    @Test fun permissionDenied() = shoot("41_denied") { MessageScreen(R.string.permission_denied, onBack = {}) }

    @Test fun smsRole() = shoot("42_sms_role") { SmsRoleScreen(onContinue = {}, onLater = {}) }

    private val steps = mapOf(SetupStep.HOME to true, SetupStep.SMS to false, SetupStep.PEOPLE to true, SetupStep.ACCESS to false)

    @Test fun firstSteps() = shoot("50_first_steps") { FirstStepsScreen(steps, SetupStep.SMS, restricted = false, onAsk = {}, onContinue = {}, onAppSettings = {}, onFinish = {}) }

    @Test fun firstStepsRestricted() = shoot("50_first_steps_restricted") { FirstStepsScreen(steps, SetupStep.SMS, restricted = true, onAsk = {}, onContinue = {}, onAppSettings = {}, onFinish = {}) }

    @Test fun callHistory() = shoot("15_call_history") {
        CallHistoryScreen(
            listOf(
                PastCallItem(PastCall("Marie", now - 40 * 60_000, placed = false), marie),
                PastCallItem(PastCall("Jules", now - 26 * 3_600_000L, placed = true, number = "0600000002"), jules),
                PastCallItem(PastCall("01 23 45 67 89", now - 3 * 24 * 3_600_000L, placed = false), null),
                PastCallItem(PastCall("x", now - 12 * 24 * 3_600_000L, placed = true), longName),
            ),
            now, onAll = {}, onBack = {}, onCall = {},
        )
    }

    @Test fun callHistoryEmpty() = shoot("15_call_history_empty") { CallHistoryScreen(emptyList(), now, onAll = {}, onBack = {}, onCall = {}) }

    @Test fun callConfirm() = shoot("16_call_confirm") { SimpleTheme { CallConfirmDialog(longName, onYes = {}, onNo = {}) } }

    @Test fun writeNotReady() = shoot("43_write_not_ready") { MessageScreen(R.string.write_not_ready, onBack = {}) }

    @Test fun newFamilyCode() = shoot("54_family_code") { SimpleTheme { SetFamilyCodeScreen(null, onEdit = {}, onSubmit = { _, _ -> }, onBack = {}) } }

    @Test fun settingsMenu() = shoot("51_settings_menu") {
        SimpleTheme {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingsTopBar("Réglages famille", onBack = null)
                SettingsCard { SetupChecklist(steps, SetupStep.SMS, restricted = false, onAsk = {}, onContinue = {}, onAppSettings = {}) }
                SettingsMenuItem(Icons.Filled.Sms, "Messages", "À activer") {}
                SettingsMenuItem(Icons.Filled.People, "Proches et photos", "Qui apparaît pour appeler, et leurs photos") {}
            }
        }
    }

    @Test fun themePresets() = shoot("52_theme_presets") {
        SimpleTheme {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                ThemePresetPicker(selected = ThemePreset.CHESTNUT, onSelect = {})
            }
        }
    }

    private companion object {
        val VARIANTS = listOf(
            Triple("phone", PHONE, 1f),
            Triple("small", "fr-rFR-w320dp-h568dp-xhdpi", 1f),
            Triple("font200", PHONE, 2f),
            // The largest letters together with the largest display: what a person who sees badly really has.
            Triple("huge", "fr-rFR-w320dp-h650dp-xhdpi", 2f),
            Triple("huge360", "fr-rFR-w360dp-h740dp-xhdpi", 2f),
            // Google Play phone screenshots: 1080 × 1920 px (9:16, within Play's 2:1 limit), copied to fastlane/metadata/android/*/images/phoneScreenshots.
            Triple("store", "fr-rFR-w360dp-h640dp-xxhdpi", 1f),
        )
    }
}

private const val PHONE = "fr-rFR-w411dp-h891dp-xxhdpi"
