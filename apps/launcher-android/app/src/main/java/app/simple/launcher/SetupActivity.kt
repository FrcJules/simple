package app.simple.launcher

import android.Manifest
import androidx.activity.compose.BackHandler
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Sms
import app.simple.launcher.notifications.NotificationParser
import app.simple.launcher.ui.SettingsCard
import app.simple.launcher.ui.SettingsMenuItem
import app.simple.launcher.ui.SettingsTopBar
import app.simple.launcher.ui.SetupChecklist
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Switch
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.simple.launcher.ui.SimpleTheme
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import app.simple.launcher.apps.AppInfo
import app.simple.launcher.apps.InstalledApps
import app.simple.launcher.config.HomeConfig
import app.simple.launcher.config.TileAction
import app.simple.launcher.config.TileConfig
import app.simple.launcher.config.TileEditing
import app.simple.launcher.config.UiConfigJson
import app.simple.launcher.reminders.ReminderAlarms
import app.simple.launcher.reminders.ReminderStore
import app.simple.launcher.ui.HomeTilesEditor
import app.simple.launcher.ui.RemindersEditor
import app.simple.launcher.ui.ThemePresetPicker
import app.simple.launcher.ui.SecondaryButton
import app.simple.launcher.calls.MissedCallStore
import app.simple.launcher.config.ThemeConfig
import app.simple.launcher.config.ThemePreset
import app.simple.launcher.ui.applyWindowTheme
import app.simple.launcher.config.ParseResult
import app.simple.launcher.config.UiConfigParser
import app.simple.launcher.config.UiConfigStore
import app.simple.launcher.messages.MessageDiagnostics
import app.simple.launcher.messages.MessageStore
import app.simple.launcher.security.FamilyLock
import app.simple.launcher.security.LegacyHubCleanup
import app.simple.launcher.sms.SmsAccess
import app.simple.launcher.sms.SmsComponents
import app.simple.launcher.sms.SmsRole
import app.simple.launcher.ui.EnterFamilyCodeScreen
import app.simple.launcher.ui.FamilyCodeNotSetScreen
import app.simple.launcher.ui.SetFamilyCodeScreen
import app.simple.launcher.photos.ContactPhotoStore
import app.simple.launcher.ui.Avatar
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Family-only settings (messages, people, home screen, erasing). Not reachable from Jean-Pierre's home screen. */
class SetupActivity : ComponentActivity() {
    private val contactsVm: ContactsViewModel by viewModels()
    private val photoStore by lazy { ContactPhotoStore(this) }
    private var pickFor by mutableStateOf<Long?>(null)
    private var photoFailed by mutableStateOf(false)

    private val picker = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        val id = pickFor
        pickFor = null
        if (uri != null && id != null) {
            lifecycleScope.launch(Dispatchers.IO) {
                val ok = photoStore.save(id, contentResolver, uri)
                withContext(Dispatchers.Main) {
                    photoFailed = !ok
                    contactsVm.refresh()
                }
            }
        }
    }

    private val uiStore by lazy { UiConfigStore(this) }
    private var appearanceMessage by mutableStateOf<String?>(null)

    /** Reads at most MAX_CHARS + 1 characters: a larger file is refused by the parser without being loaded whole. */
    private val configPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val text = try {
                contentResolver.openInputStream(uri)?.bufferedReader()?.use { r ->
                    val buf = CharArray(UiConfigParser.MAX_CHARS + 1)
                    String(buf, 0, maxOf(r.read(buf), 0))
                }.orEmpty()
            } catch (e: java.io.IOException) {
                ""
            }
            appearanceVersion++
            appearanceMessage = when (val r = uiStore.import(text)) {
                is ParseResult.Ok -> getString(R.string.setup_appearance_ok)
                is ParseResult.Error -> getString(R.string.setup_appearance_error, r.message)
            }
        }
    }

    /** Bumped to redraw the messages trail after a refresh or an erase. */
    private var trailVersion by mutableStateOf(0)

    /** App names and icons looked up for the editor, once each. */
    private val tileApps = HashMap<String, AppInfo?>()

    /** Stores the new rubriques, keeping the colours and text size as they are. False if the result were refused (it never should be). */
    private fun saveTiles(tiles: List<TileConfig>): Boolean {
        val current = uiStore.load()
        val updated = current.copy(home = current.home.copy(tiles = tiles))
        // The colours stay as they were: a file accepted before the colour-blind rule must not block editing the tiles.
        return uiStore.import(UiConfigJson.write(updated), colourBlindSafe = false) is ParseResult.Ok
    }

    /** Applies a ready-made palette, keeping the tiles and the text size as they are. */
    private fun applyPreset(preset: ThemePreset): Boolean = uiStore.import(UiConfigJson.write(uiStore.load().withPreset(preset))) is ParseResult.Ok

    /** Bumped after every import, reset or palette choice, so the palette mark is read again from what is stored. */
    private var appearanceVersion by mutableStateOf(0)

    private val lock by lazy { FamilyLock(this) }

    /** Whether Simple is the phone's SMS app; refreshed when this screen comes back from the system dialog. */
    private var smsHeld by mutableStateOf(false)

    /** The last answer of the system dialog: true = accepted, false = refused, null = not asked yet. */
    private var smsRoleAnswer by mutableStateOf<Boolean?>(null)

    /** Installed by hand (not from a store) on a phone that restricts such apps (Android 13+): some switches stay greyed out until allowed. */
    private val sideloaded: Boolean by lazy {
        Build.VERSION.SDK_INT >= 33 && try {
            packageManager.getInstallSourceInfo(packageName).installingPackageName == null
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    /** Direct mode: the SMS permissions are given, so old and new SMS are copied in and messages are sent without the SMS role. */
    private var directSms by mutableStateOf(false)
    private var copiedSms by mutableStateOf<Int?>(null)

    private val smsPermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        directSms = SmsAccess.direct(this)
        if (directSms) copySms()
    }

    private fun copySms() {
        lifecycleScope.launch {
            val result = withContext(Dispatchers.IO) { runCatching { SmsComponents.syncNew(this@SetupActivity) } }
            copiedSms = result.getOrDefault(0)
            if (result.isSuccess) ProfileStore(this@SetupActivity).markSmsImported()
        }
    }

    private val smsRoleResult = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        smsHeld = SmsRole.isHeld(this)
        directSms = SmsAccess.direct(this)
        smsRoleAnswer = smsHeld
        if (smsHeld) ProfileStore(this).setSmsRoleDeclined(false)
    }

    private var notificationsOn by mutableStateOf(true)

    /** Android's own question; once it was refused for good, only its settings can change the answer. */
    private val askNotifications = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        notificationsOn = ok && NotificationManagerCompat.from(this).areNotificationsEnabled()
        if (!ok) openNotificationSettings()
    }

    private fun allowNotifications() {
        if (Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) askNotifications.launch(Manifest.permission.POST_NOTIFICATIONS)
        else openNotificationSettings()
    }

    private fun openNotificationSettings() {
        openingChild = true
        startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, packageName))
    }

    private var homeHeld by mutableStateOf(false)
    private var accessOn by mutableStateOf(false)
    private var contactsOn by mutableStateOf(false)

    private val askContactsPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        contactsOn = ok
        if (ok) contactsVm.refresh()
    }

    /** Null until the family has answered Android's question; false means it was refused or could not be shown. */
    private var homeRoleAnswer by mutableStateOf<Boolean?>(null)

    private val homeRoleResult = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        openingChild = false
        homeHeld = HomeRole.isHeld(this)
        homeRoleAnswer = homeHeld
    }

    private fun requestHomeRole() {
        openingChild = true // the system dialog is not "leaving" the settings
        try {
            homeRoleResult.launch(HomeRole.requestIntent(this))
        } catch (e: android.content.ActivityNotFoundException) {
            openingChild = false
            homeRoleAnswer = false
        }
    }

    private fun requestSmsRole() {
        val intent = SmsRole.requestIntent(this) ?: return
        openingChild = true // the system dialog is not "leaving" the settings
        try {
            smsRoleResult.launch(intent)
        } catch (e: android.content.ActivityNotFoundException) {
            openingChild = false
            smsRoleAnswer = false
        }
    }

    private fun openAppInfo() {
        openingChild = true
        smsRoleAnswer = null // the family is about to change what Android allows: the old answer no longer counts
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.fromParts("package", packageName, null)))
    }
    private var unlocked by mutableStateOf(false)

    /** Set just before this screen deliberately opens another one (photo or file picker, Android's notification settings). */
    private var openingChild = false

    /** Whether a family code exists. Read again at every return: another window of these settings may have chosen one meanwhile. */
    private var codeSet by mutableStateOf(false)

    /** When this screen was last left, on the phone's own clock. */
    private var leftAt = 0L

    /** How many times this screen was left: an answer computed before the last time no longer opens anything. */
    private var timesLeft = 0

    override fun onStart() {
        super.onStart()
        // Another screen opened from here and never came back (Home was touched): the settings do not wait unlocked.
        if (unlocked && leftAt > 0 && SystemClock.elapsedRealtime() - leftAt > AWAY_MS) unlocked = false
        codeSet = lock.isSet()
        lifecycleScope.launch(Dispatchers.IO) { MissedCallStore.get(this@SetupActivity).purge() } // the family may only ever open the settings
    }

    /** Opened by the hidden gesture of the home screen (not from the app list): see [FamilyCodeNotSetScreen]. */
    private var fromHome = false

    /** Leaving the settings locks them again; opening a picker or Android settings from here does not. */
    override fun onStop() {
        super.onStop()
        timesLeft++
        if (openingChild) openingChild = false else unlocked = false
        leftAt = SystemClock.elapsedRealtime()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        fromHome = savedInstanceState?.getBoolean(STATE_FROM_HOME) ?: intent.getBooleanExtra(EXTRA_FROM_HOME, false)
        // The settings show the names and photos of the family: keep them out of screenshots and the recent-apps view.
        window.setFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE, android.view.WindowManager.LayoutParams.FLAG_SECURE)
        super.onCreate(savedInstanceState)
        applyWindowTheme(ThemeConfig.Default)
        codeSet = lock.isSet()
        // The family may open only the settings after an update (Simple not yet the home app): the old pairing is erased here too.
        if (savedInstanceState == null) Thread { LegacyHubCleanup(applicationContext).runOnce() }.start()
        onCreateContent()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_FROM_HOME, fromHome)
    }

    override fun onResume() {
        super.onResume()
        smsHeld = SmsRole.isHeld(this)
        homeHeld = HomeRole.isHeld(this)
        notificationsOn = NotificationManagerCompat.from(this).areNotificationsEnabled()
        accessOn = hasNotificationAccess()
        contactsOn = ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED
        directSms = SmsAccess.direct(this)
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) {
            contactsVm.refresh()
        }
    }

    private var codeWork = false

    /**
     * Checking a code is slow on purpose (PBKDF2): done off the main thread, one at a time. The answer is dropped if this screen was
     * left meanwhile: the settings must never be found open on the next return.
     */
    private fun <T> offMain(work: () -> T, then: (T) -> Unit) {
        if (codeWork) return
        codeWork = true
        val before = timesLeft
        lifecycleScope.launch {
            val result = try {
                withContext(Dispatchers.Default) { work() }
            } finally {
                codeWork = false
            }
            codeSet = lock.isSet()
            if (timesLeft == before && lifecycle.currentState.isAtLeast(androidx.lifecycle.Lifecycle.State.STARTED)) then(result)
        }
    }

    private fun onCreateContent() {
        val profile = ProfileStore(this)
        setContent {
            SimpleTheme {
                if (!unlocked) {
                    var gateError by remember { mutableStateOf<String?>(null) }
                    var lockedSeconds by remember { mutableStateOf(lock.lockedSeconds()) }
                    if (!codeSet && fromHome) {
                        FamilyCodeNotSetScreen(onBack = { finish() }) // never lets the home screen choose the family's code
                    } else if (!codeSet) {
                        SetFamilyCodeScreen(gateError, onEdit = { gateError = null }, onBack = { finish() }, onSubmit = { code, again ->
                            // The two fields are compared first: a typing slip is the likeliest mistake.
                            gateError = when {
                                code != again -> getString(R.string.family_code_mismatch)
                                lock.problemWith(code) == FamilyLock.Problem.LENGTH -> getString(R.string.family_code_length)
                                lock.problemWith(code) == FamilyLock.Problem.OBVIOUS -> getString(R.string.family_code_obvious)
                                else -> { offMain({ lock.set(code) }) { chosen -> if (chosen) unlocked = true }; null }
                            }
                        })
                    } else {
                        EnterFamilyCodeScreen(gateError, lockedSeconds, onEdit = { gateError = null }, onBack = { finish() }, onSubmit = { code ->
                            offMain({ lock.verify(code) }) { r ->
                                when (r) {
                                    FamilyLock.Result.Ok -> unlocked = true
                                    is FamilyLock.Result.Wrong -> gateError = resources.getQuantityString(R.plurals.family_code_wrong, r.triesLeft, r.triesLeft)
                                    is FamilyLock.Result.Locked -> { gateError = null; lockedSeconds = r.seconds }
                                }
                            }
                        })
                    }
                    return@SimpleTheme
                }
                var name by remember { mutableStateOf(profile.name()) }
                var section by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(Section.MENU) }
                var nameSaved by remember { mutableStateOf(false) }
                var erased by remember { mutableStateOf<Int?>(null) }
                val scroll = rememberScrollState()
                androidx.compose.runtime.LaunchedEffect(section) {
                    scroll.scrollTo(0)
                    nameSaved = false; erased = null; appearanceMessage = null // a confirmation belongs to the screen where it was given
                }
                BackHandler(enabled = section != Section.MENU) { section = Section.MENU }
                Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).verticalScroll(scroll), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SettingsTopBar(stringResource(section.title), onBack = if (section == Section.MENU) null else ({ section = Section.MENU }))
                    when (section) {
                        Section.MENU -> {
                            SettingsCard {
                                Text(stringResource(R.string.step_title), fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
                                if (homeHeld && contactsOn && accessOn) {
                                    Text(stringResource(R.string.step_all_done), fontSize = 16.sp)
                                } else SetupChecklist(
                                    homeDone = homeHeld, contactsDone = contactsOn, messagesDone = accessOn,
                                    onHome = { requestHomeRole() },
                                    onContacts = { askContactsPermission.launch(Manifest.permission.READ_CONTACTS) },
                                    onMessages = { openingChild = true; startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                                    onAppSettings = { openAppInfo() },
                                )
                                if (homeRoleAnswer == false && !homeHeld) Text(stringResource(R.string.setup_home_refused), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                            }
                            SettingsMenuItem(Icons.Filled.Sms, stringResource(R.string.setup_sec_messages), stringResource(if (accessOn) R.string.setup_sec_messages_on else R.string.setup_sec_messages_off)) { section = Section.MESSAGES }
                            SettingsMenuItem(Icons.Filled.People, stringResource(R.string.setup_sec_people), stringResource(R.string.setup_sec_people_sub)) { section = Section.PEOPLE }
                            SettingsMenuItem(Icons.Filled.Palette, stringResource(R.string.setup_sec_home), stringResource(R.string.setup_sec_home_sub)) { section = Section.HOME }
                            SettingsMenuItem(Icons.Filled.Alarm, stringResource(R.string.setup_sec_reminders), stringResource(R.string.setup_sec_reminders_sub)) { section = Section.REMINDERS }
                            SettingsMenuItem(Icons.Filled.Delete, stringResource(R.string.setup_sec_erase), stringResource(R.string.setup_sec_erase_sub)) { section = Section.ERASE }
                            Text(stringResource(R.string.setup_menu_hint), fontSize = 15.sp)
                        }
                        Section.MESSAGES -> {
                            Text(stringResource(R.string.setup_messages_how), fontSize = 16.sp)
                            SmsAppLine()
                    // What is missing, and a button for each fix (the family reads this, Jean-Pierre does not).
                    Text(stringResource(if (smsHeld) R.string.setup_sms_held else R.string.setup_sms_not_held), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(if (accessOn) R.string.setup_access_on else R.string.setup_access_off), fontSize = 18.sp)
                    if (!accessOn) {
                        // WhatsApp (and SMS announced by the phone's messaging app) only reach Simple through this switch.
                        Button(
                            onClick = { openingChild = true; startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)); accessOn = hasNotificationAccess() },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        ) { Text(stringResource(R.string.setup_open_access), fontSize = 18.sp) }
                    }
                    if (BuildConfig.SMS_DIRECT_MODE_OFFERED && !smsHeld) {
                        // Direct mode: works even when Android refuses the SMS role (the usual case for an app installed by hand).
                        Text(stringResource(if (directSms) R.string.setup_sms_direct_on else R.string.setup_sms_direct_off), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Button(
                            onClick = { openingChild = true; if (directSms) copySms() else smsPermissions.launch(arrayOf(Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS, Manifest.permission.RECEIVE_SMS)) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        ) { Text(stringResource(if (directSms) R.string.setup_sms_copy else R.string.setup_sms_direct_allow), fontSize = 18.sp) }
                        copiedSms?.let { Text(resources.getQuantityString(R.plurals.setup_sms_copied, it, it), fontSize = 18.sp) }
                    }
                    if (!smsHeld) {
                        if (SmsRole.requestIntent(this@SetupActivity) != null) {
                            Button(onClick = { requestSmsRole() }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                                Text(stringResource(R.string.setup_sms_offer), fontSize = 18.sp)
                            }
                            if (smsRoleAnswer == false) Text(stringResource(R.string.setup_sms_refused), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        } else {
                            Text(stringResource(R.string.setup_sms_unavailable), fontSize = 18.sp)
                        }
                    }
                    val trail = remember(trailVersion) { MessageDiagnostics.lines(this@SetupActivity) }
                    Text(stringResource(R.string.setup_trail_title), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.setup_trail_help), fontSize = 18.sp)
                    if (trail.isEmpty()) Text(stringResource(R.string.setup_trail_empty), fontSize = 18.sp)
                    trail.take(12).forEach { Text(it, fontSize = 18.sp) }
                    OutlinedButton(onClick = { trailVersion++ }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                        Text(stringResource(R.string.setup_trail_refresh), fontSize = 18.sp)
                    }
                    if (smsRoleAnswer == true) Text(stringResource(R.string.setup_sms_done), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    if (sideloaded && (smsRoleAnswer == false || !accessOn)) {
                        // Android 13+ blocks some access for an app that was not installed from a store until it is allowed by hand.
                        Text(stringResource(R.string.setup_restricted_hint), fontSize = 18.sp)
                        Button(onClick = { openAppInfo() }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                            Text(stringResource(R.string.setup_open_app_info), fontSize = 18.sp)
                        }
                    }

                        }
                        Section.PEOPLE -> {
                    val contacts by contactsVm.contacts.collectAsStateWithLifecycle()
                    val all by contactsVm.allContacts.collectAsStateWithLifecycle()
                    val chosen by contactsVm.chosen.collectAsStateWithLifecycle()
                    var query by remember { mutableStateOf("") }
                    var granted by remember {
                        mutableStateOf(ContextCompat.checkSelfPermission(this@SetupActivity, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED)
                    }
                    val askContacts = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
                        granted = ok
                        if (ok) { contactsVm.refresh(); contactsVm.loadAll() }
                    }
                    androidx.compose.runtime.LaunchedEffect(granted) { if (granted) contactsVm.loadAll() }

                    Text(stringResource(R.string.setup_favorites), fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
                    Text(stringResource(R.string.setup_favorites_help), fontSize = 18.sp)
                    if (granted) Text(resources.getQuantityString(R.plurals.setup_contacts_read, all.size, all.size), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    if (!granted) {
                        Button(onClick = { askContacts.launch(Manifest.permission.READ_CONTACTS) }, modifier = Modifier.heightIn(min = 52.dp)) {
                            Text(stringResource(R.string.setup_contacts_allow), fontSize = 18.sp)
                        }
                    } else {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            label = { Text(stringResource(R.string.setup_favorites_search), fontSize = 18.sp) },
                            textStyle = androidx.compose.ui.text.TextStyle(fontSize = 18.sp),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
                        )
                        ContactPickerRows.rows(all, chosen, query).forEach { c ->
                            val on = c.id in chosen
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 52.dp)
                                    .toggleable(value = on, role = Role.Switch, onValueChange = { contactsVm.toggle(c.id) }),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Switch(checked = on, onCheckedChange = null)
                                Text(c.name, fontSize = 18.sp, modifier = Modifier.weight(1f))
                                Text(stringResource(if (on) R.string.setup_favorites_on else R.string.setup_favorites_off), fontSize = 18.sp)
                            }
                        }
                        if (all.size > ContactPickerRows.LIMIT && query.isBlank()) Text(stringResource(R.string.setup_favorites_more), fontSize = 18.sp)
                    }

                    Text(stringResource(R.string.setup_people), fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
                    if (contacts.isEmpty()) Text(stringResource(R.string.setup_people_empty))
                    val helpers by contactsVm.helpers.collectAsStateWithLifecycle()
                    val helping = contacts.count { it.id in helpers }
                    if (contacts.isNotEmpty()) {
                        Text(stringResource(R.string.setup_help_how, FavoritesStore.MAX_HELPERS), fontSize = 18.sp)
                        val tiles = remember(appearanceVersion) { uiStore.load().home.tiles }
                        val onHome = tiles.any { it.action == TileAction.HELP }
                        if (helping > 0 && !onHome && TileEditing.canAdd(tiles)) {
                            Button(onClick = { saveTiles(TileEditing.addBuiltIn(tiles, TileAction.HELP)); appearanceVersion++ }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                                Text(stringResource(R.string.setup_help_add), fontSize = 18.sp)
                            }
                        }
                        if (onHome) Text(stringResource(R.string.setup_help_on_home), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }
                    if (photoFailed) Text(stringResource(R.string.setup_photo_failed), fontSize = 16.sp)
                    contacts.forEach { c ->
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Avatar(c, Modifier.size(72.dp), initialSize = 36.sp)
                            Column(Modifier.weight(1f)) {
                                Text(c.name, fontSize = 18.sp)
                                val helps = c.id in helpers
                                Row(
                                    Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(
                                        value = helps, enabled = helps || helping < FavoritesStore.MAX_HELPERS, role = Role.Switch,
                                        onValueChange = { contactsVm.toggleHelper(c.id) },
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Switch(checked = helps, onCheckedChange = null, enabled = helps || helping < FavoritesStore.MAX_HELPERS)
                                    Text(stringResource(R.string.setup_help_person), fontSize = 18.sp, modifier = Modifier.weight(1f))
                                }
                                OutlinedButton(onClick = {
                                    pickFor = c.id
                                    openingChild = true
                                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                }) { Text(stringResource(R.string.setup_photo_choose), fontSize = 18.sp) }
                                if (c.photoUri?.startsWith("file:") == true) {
                                    ConfirmedButton(stringResource(R.string.setup_photo_remove)) {
                                        photoStore.remove(c.id)
                                        contactsVm.refresh()
                                    }
                                }
                            }
                        }
                    }
                        }
                        Section.HOME -> {
                            if (Build.VERSION.SDK_INT >= 33) {
                                OutlinedButton(onClick = { openingChild = true; startActivity(Intent(Settings.ACTION_APP_LOCALE_SETTINGS, android.net.Uri.fromParts("package", packageName, null))) }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                                    Text(stringResource(R.string.setup_language), fontSize = 18.sp)
                                }
                            }
                    OutlinedTextField(name, { name = it; nameSaved = false }, label = { Text(stringResource(R.string.setup_name)) }, modifier = Modifier.fillMaxWidth())
                            Button(onClick = { profile.saveName(name); nameSaved = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(stringResource(R.string.setup_save), fontSize = 18.sp) }
                            if (nameSaved) Text(stringResource(R.string.setup_saved), fontSize = 16.sp)
                    var tiles by remember { mutableStateOf(uiStore.load().home.tiles) }
                    HomeTilesEditor(
                        tiles = tiles,
                        appInfo = { pkg -> tileApps.getOrPut(pkg) { InstalledApps.info(packageManager, pkg) } },
                        loadApps = { InstalledApps.launchable(packageManager, packageName) },
                        onChange = { new -> if (saveTiles(new)) tiles = new },
                        onReset = { saveTiles(HomeConfig.Default.tiles); tiles = HomeConfig.Default.tiles },
                    )

                    Text(stringResource(R.string.setup_colors_title), fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
                    val preset = remember(appearanceVersion) { uiStore.load().theme.let { t -> ThemePreset.entries.firstOrNull { it.matches(t) } } }
                    ThemePresetPicker(selected = preset, onSelect = { p ->
                        appearanceMessage = getString(if (applyPreset(p)) R.string.setup_colors_ok else R.string.setup_colors_error)
                        appearanceVersion++
                    })

                    Text(stringResource(R.string.setup_appearance_title), fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.semantics { heading() })
                    SecondaryButton(onClick = { openingChild = true; configPicker.launch(arrayOf("*/*")) }, modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp)) { Text(stringResource(R.string.setup_appearance_import), fontSize = 18.sp) }
                    ConfirmedButton(stringResource(R.string.setup_appearance_reset_button)) {
                        uiStore.reset()
                        appearanceVersion++
                        appearanceMessage = getString(R.string.setup_appearance_reset)
                    }
                    appearanceMessage?.let { Text(it, fontSize = 16.sp) }

                    // Home screen: Android only makes Simple the phone's home when the family says yes to its own question.
                    Text(stringResource(R.string.setup_home_title), fontSize = 22.sp, modifier = Modifier.semantics { heading() })
                    Text(stringResource(if (homeHeld) R.string.setup_home_held else R.string.setup_home_not_held), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    if (!homeHeld) {
                        Button(onClick = { requestHomeRole() }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                            Text(stringResource(R.string.setup_home_offer), fontSize = 18.sp)
                        }
                        if (Build.VERSION.SDK_INT < 29) Text(stringResource(R.string.setup_home_list_hint), fontSize = 18.sp)
                        if (homeRoleAnswer == false) Text(stringResource(R.string.setup_home_refused), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }

                    var feedbackOn by remember { mutableStateOf(profile.feedbackEnabled()) }
                    Row(
                        Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(value = feedbackOn, role = Role.Switch, onValueChange = {
                            feedbackOn = it
                            profile.setFeedbackEnabled(it)
                            if (it) app.simple.launcher.feedback.Feedback(this@SetupActivity) { true }.sent() // a try, so the family hears what was switched on
                        }),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Switch(checked = feedbackOn, onCheckedChange = null)
                        Text(stringResource(R.string.setup_feedback), fontSize = 18.sp, modifier = Modifier.weight(1f))
                        Text(stringResource(if (feedbackOn) R.string.setup_yes else R.string.setup_no), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    }

                        }
                        Section.REMINDERS -> {
                            val store = remember { ReminderStore.get(this@SetupActivity) }
                            val reminders by store.all.collectAsStateWithLifecycle()
                            fun change(work: () -> Unit) {
                                lifecycleScope.launch(Dispatchers.IO) {
                                    work()
                                    ReminderAlarms.schedule(applicationContext)
                                }
                            }
                            RemindersEditor(
                                reminders, canNotify = notificationsOn,
                                onAllowNotifications = { allowNotifications() },
                                onAdd = { label, minute -> change { store.add(label, minute) } },
                                removeButton = { r -> ConfirmedButton(stringResource(R.string.reminders_remove)) { change { store.remove(r.id); ReminderAlarms.silence(applicationContext, r.id) } } },
                            )
                        }
                        Section.ERASE -> {
                    ConfirmedButton(stringResource(R.string.setup_erase_messages)) {
                        MissedCallStore.get(this@SetupActivity).clear() // first: a message store that fails must not keep the calls
                        MessageStore.get(this@SetupActivity).clear()
                        MessageDiagnostics.clear(this@SetupActivity)
                        trailVersion++
                        erased = R.string.setup_erased_messages
                    }
                    ConfirmedButton(stringResource(R.string.setup_erase_photos)) {
                        photoStore.clearAll()
                        contactsVm.refresh()
                        erased = R.string.setup_erased_photos
                    }
                    ConfirmedButton(stringResource(R.string.setup_erase_reminders)) {
                        lifecycleScope.launch(Dispatchers.IO) {
                            val store = ReminderStore.get(this@SetupActivity)
                            val ids = store.all.value.map { it.id }
                            store.clear()
                            ids.forEach { ReminderAlarms.silence(applicationContext, it) }
                            ReminderAlarms.schedule(applicationContext)
                            withContext(Dispatchers.Main) { erased = R.string.setup_erased_reminders }
                        }
                    }
                    ConfirmedButton(stringResource(R.string.setup_erase_people)) {
                        FavoritesStore(this@SetupActivity).clear()
                        contactsVm.refresh()
                        erased = R.string.setup_erased_people
                    }
                            erased?.let { Text(stringResource(it), fontSize = 18.sp, fontWeight = FontWeight.Bold) }
                        }
                    }
                }
            }
        }
    }

    private enum class Section(val title: Int) {
        MENU(R.string.setup_title), MESSAGES(R.string.setup_sec_messages), PEOPLE(R.string.setup_sec_people),
        HOME(R.string.setup_sec_home), REMINDERS(R.string.setup_sec_reminders), ERASE(R.string.setup_sec_erase),
    }

    /** Which messaging app the phone uses and whether Simple can see its notifications: the usual reason for "no messages". */
    @androidx.compose.runtime.Composable
    private fun SmsAppLine() {
        val pkg = android.provider.Telephony.Sms.getDefaultSmsPackage(this)
        val text = when {
            pkg == null -> stringResource(R.string.setup_sms_app_none)
            else -> {
                val label = runCatching { packageManager.getApplicationLabel(packageManager.getApplicationInfo(pkg, 0)).toString() }.getOrDefault(pkg)
                stringResource(if (NotificationParser.isSmsApp(pkg)) R.string.setup_sms_app_ok else R.string.setup_sms_app_unknown, label)
            }
        }
        Text(text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
    }

    companion object {
        /** Long enough to change a setting of Android or pick a photo. */
        private const val AWAY_MS = 5 * 60_000L

        /** Set by the home screen's hidden gesture. */
        const val EXTRA_FROM_HOME = "from_home"
        private const val STATE_FROM_HOME = "from_home"
    }

    private fun hasNotificationAccess() = NotificationManagerCompat.getEnabledListenerPackages(this).contains(packageName)
}

/** A destructive action needs two touches: the first one only asks, and still says what it is about. */
@androidx.compose.runtime.Composable
private fun ConfirmedButton(label: String, onConfirmed: () -> Unit) {
    var armed by remember { mutableStateOf(false) }
    OutlinedButton(onClick = { if (armed) { armed = false; onConfirmed() } else armed = true }, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Text(if (armed) "$label ? " + stringResource(R.string.setup_erase_again) else label, fontSize = 18.sp)
    }
}
