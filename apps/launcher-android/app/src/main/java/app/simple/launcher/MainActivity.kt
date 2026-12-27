package app.simple.launcher

import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.coroutines.flow.first
import app.simple.launcher.messages.ReadAloud
import java.lang.ref.WeakReference
import app.simple.launcher.notifications.SimpleNotificationListener
import app.simple.launcher.ui.CallHistoryScreen
import app.simple.launcher.ui.CALL_WAIT_MS
import app.simple.launcher.setup.SetupStep
import app.simple.launcher.setup.SetupAsk
import android.Manifest
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import app.simple.launcher.apps.AppInfo
import app.simple.launcher.apps.InstalledApps
import app.simple.launcher.calls.MissedCallsViewModel
import app.simple.launcher.phone.Reachability
import app.simple.launcher.reminders.ReminderTimes
import app.simple.launcher.reminders.RemindersViewModel
import app.simple.launcher.phone.Unreachable
import app.simple.launcher.ui.RepairScreen
import kotlinx.coroutines.flow.MutableStateFlow
import app.simple.launcher.phone.rememberUnreachable
import app.simple.launcher.config.TileAction
import app.simple.launcher.config.TileConfig
import app.simple.launcher.config.UiConfig
import app.simple.launcher.config.UiConfigStore
import app.simple.launcher.messages.MessageItem
import app.simple.launcher.messages.MessageStatus
import app.simple.launcher.messages.MessageStore
import app.simple.launcher.mms.MmsComponents
import app.simple.launcher.mms.MmsFiles
import app.simple.launcher.mms.MmsSendResult
import app.simple.launcher.messages.MessagesViewModel
import app.simple.launcher.feedback.Feedback
import app.simple.launcher.security.LegacyHubCleanup
import app.simple.launcher.messages.Speaker
import app.simple.launcher.messages.StoredMessage
import app.simple.launcher.notifications.Channel
import app.simple.launcher.notifications.ReplyRegistry
import app.simple.launcher.sms.MessageNotifier
import app.simple.launcher.sms.SendResult
import app.simple.launcher.sms.SmsAccess
import app.simple.launcher.sms.SmsComponents
import app.simple.launcher.sms.SmsRole
import app.simple.launcher.sms.SmsSender
import app.simple.launcher.ui.CallConfirmDialog
import app.simple.launcher.ui.CallScreen
import app.simple.launcher.ui.CallingScreen
import app.simple.launcher.ui.ConversationScreen
import app.simple.launcher.ui.FirstStepsScreen
import app.simple.launcher.ui.HELP_WAIT_MS
import app.simple.launcher.ui.HelpScreen
import app.simple.launcher.ui.HomeScreen
import app.simple.launcher.ui.applyWindowTheme
import app.simple.launcher.ui.rememberHomeStatus
import app.simple.launcher.ui.ImageViewerScreen
import app.simple.launcher.ui.LocalThemeConfig
import app.simple.launcher.ui.MessageScreen
import app.simple.launcher.ui.MessagesScreen
import app.simple.launcher.ui.PermissionRationaleScreen
import app.simple.launcher.ui.PhotoChoiceScreen
import app.simple.launcher.ui.PhotoConfirmScreen
import app.simple.launcher.ui.PickContactScreen
import app.simple.launcher.ui.ReplyConfirmScreen
import app.simple.launcher.ui.SmsRoleScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private enum class Screen { HOME, FIRST_STEPS, RATIONALE, DENIED, CALL, CALL_HISTORY, SMS_ROLE, MESSAGES, PICK_RECIPIENT, MESSAGE, REPLY, PHOTO_CHOICE, PHOTO_CONFIRM, WRITE_NOT_READY, SMS_DENIED, APP_MISSING, REPAIR, HELP }

    private val contactsVm: ContactsViewModel by viewModels()
    private val messagesVm: MessagesViewModel by viewModels()
    private val missedCallsVm: MissedCallsViewModel by viewModels()
    private val remindersVm: RemindersViewModel by viewModels()
    private var repairing by mutableStateOf(Unreachable.AIRPLANE)
    private val profile by lazy { ProfileStore(this) }
    private val uiConfigStore by lazy { UiConfigStore(this) }
    private var uiConfig by mutableStateOf(UiConfig.Default)
    private var uiConfigStamp: String? = null

    /** We are the phone's home app: Back has nowhere to go and must not close the screen everything starts from. */
    private var isHomeApp by mutableStateOf(false)
    private val feedback by lazy { Feedback(this) { profile.feedbackEnabled() } }
    private var speakerInstance: Speaker? = null
    private val speaking = MutableStateFlow(false)
    private fun speaker() = speakerInstance ?: Speaker(applicationContext, speaking).also { speakerInstance = it }
    private var screen by mutableStateOf(Screen.HOME)

    /** Something is still to be allowed: the home screen shows a plain way in to the first steps for whoever installs the app. */
    private var needsSetup by mutableStateOf(false)

    /** Set while "J'appelle X…" is shown; null otherwise. Kept separate so the call screen can never exist without a contact. */
    private var calling by mutableStateOf<Contact?>(null)

    /** "Rappeler" was touched on the home screen: the same question as everywhere before a call. */
    private var callBack by mutableStateOf<Contact?>(null)
    private var seniorName by mutableStateOf("")

    /** The conversation being read, by its thread key: the live item is looked up so a late photo or message still shows. */
    private var openThreadKey by mutableStateOf<String?>(null)

    /** A conversation that does not exist yet (writing to someone for the first time, or a `sms:` link). */
    private var composeItem by mutableStateOf<MessageItem?>(null)
    private var replyText by mutableStateOf("")

    /** The WhatsApp notification an answer will go through, noted when the confirmation opens and checked again at "Envoyer". */
    private var replyTargetKey: String? = null
    private var sendingReply = false

    /** "Plus tard" on the SMS-role screen lasts until the app is restarted; only a "no" in Android's own dialog is remembered. */
    private var smsRoleLater = false

    /** The picture about to be sent (camera or picker), shown for confirmation. */
    private var photoToSend by mutableStateOf<Uri?>(null)
    private var sendingPhoto by mutableStateOf(false)
    private var cameraTarget: Uri? = null

    private val takePicture = registerForActivityResult(ActivityResultContracts.TakePicture()) { taken ->
        val target = cameraTarget
        cameraTarget = null
        if (taken && target != null) {
            photoToSend = target
            notice = null
            screen = Screen.PHOTO_CONFIRM
        } else {
            discardTransferPhoto(target) // cancelled (or the process was restarted): never leave the camera's file behind
            if (target == null) failure(R.string.photo_send_failed)
        }
    }

    private val pickPicture = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            photoToSend = uri
            notice = null
            screen = Screen.PHOTO_CONFIRM
        }
    }

    /** The picture shown full screen, if any (path of a private file). */
    private var viewingImage by mutableStateOf<String?>(null)
    private var importing by mutableStateOf(false)

    /** A short explanation shown on the conversation screen (e.g. nothing was heard), as text and not a fleeting toast. */
    private var notice by mutableStateOf<Int?>(null)

    private val permissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        profile.markContactsAsked()
        contactsVm.refresh()
        messagesVm.refresh()
        // Contacts refused: explain simply. Only the call permission refused: still fine, the dialer is used instead.
        screen = if (granted(Manifest.permission.READ_CONTACTS)) Screen.CALL else Screen.DENIED
    }

    /** Bumped whenever we come back from one of Android's own screens, so the first-start guide shows what was done meanwhile. */
    private var stepsTick by mutableStateOf(0)

    private val setup = SetupAsk(this, leaving = { if (screen == Screen.FIRST_STEPS) guide = WeakReference(this) }) { step, done ->
        stepsTick++
        if (step == SetupStep.PEOPLE) {
            profile.markContactsAsked()
            contactsVm.refresh()
            messagesVm.refresh()
        }
        if (step == SetupStep.SMS) onSmsRoleAnswered(done)
    }

    /**
     * Android opens its new home app in a task of its own: a second copy of this screen, in front of the one where the family was
     * answering the questions. The new copy takes the guide over and closes the old one.
     */
    private fun takeOverGuide(): Boolean {
        val other = guide?.get() ?: return false
        if (other === this || other.isFinishing || other.isDestroyed || other.screen != Screen.FIRST_STEPS || !other.setup.inUse) return false
        guide = null
        setup.takeOver(other.setup)
        other.finishAndRemoveTask()
        screen = Screen.FIRST_STEPS
        return true
    }

    private fun openAppSettings() {
        startActivity(Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))
    }

    /** Direct mode (Android did not make us the SMS app): the SMS permissions alone read old and new SMS and send. */
    private val smsPermissions = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { onSmsPermissionsAnswered() }

    /** "Écrire un message" was touched before the SMS question: go on to choosing who to write to once it is answered. */
    private var pendingWrite = false
    private val notificationsPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    private val dictation = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()?.trim().orEmpty()
        if (spoken.isNotEmpty()) {
            replyText = spoken
            notice = null
            replyTargetKey = openThreadKey?.let { ReplyRegistry.currentKey(it) }
            screen = Screen.REPLY
        } else {
            // Closing the microphone window is not "nothing heard": only say so when it really listened.
            notice = if (result.resultCode == Activity.RESULT_CANCELED) null else R.string.dictate_empty
            screen = Screen.MESSAGE
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // The camera app may outlive us: keep the name of the file it is writing so we can find (and delete) it afterwards.
        cameraTarget?.lastPathSegment?.let { outState.putString(STATE_CAMERA_FILE, it) }
        // Android may kill the process while the camera or the microphone is in front: come back to the same conversation and draft.
        // Only plain text is kept (never a photo, never a call in progress); a screen that needs more falls back to its parent.
        val restorable = when (screen) {
            Screen.CALL, Screen.CALL_HISTORY, Screen.HELP, Screen.MESSAGES, Screen.PICK_RECIPIENT, Screen.MESSAGE, Screen.REPLY -> screen
            Screen.PHOTO_CHOICE, Screen.PHOTO_CONFIRM -> Screen.MESSAGE
            else -> Screen.HOME
        }
        outState.putString(STATE_SCREEN, restorable.name)
        openThreadKey?.let { outState.putString(STATE_THREAD, it) }
        composeItem?.let {
            outState.putString(STATE_COMPOSE_NUMBER, it.message.address)
        }
        if (replyText.isNotEmpty()) outState.putString(STATE_REPLY_TEXT, replyText)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadUiConfig()
        savedInstanceState?.getString(STATE_CAMERA_FILE)?.let { name ->
            val files = MmsFiles(this)
            files.transferFile(name)?.let { cameraTarget = files.uriFor(it) }
        }
        // A contact change is often told late, once we are already in front: names, faces and above all numbers follow it.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.RESUMED) {
                PeopleChanges.changes.collect {
                    if (granted(Manifest.permission.READ_CONTACTS)) {
                        contactsVm.refreshIfChanged()
                        messagesVm.refreshIfChanged()
                        missedCallsVm.refresh() // "Rappeler" must never offer a number that was just corrected
                    }
                    delay(PEOPLE_CHANGES_PAUSE_MS) // a contacts synchronisation tells its changes in bursts
                }
            }
        }
        // The home display was removed: its old pairing (address, fingerprint, token, Keystore key) is erased once, off the main thread.
        if (savedInstanceState == null) lifecycleScope.launch(Dispatchers.IO) { LegacyHubCleanup(this@MainActivity).runOnce() }
        if (savedInstanceState == null) {
            // The first start of the app, opened from its icon (not by a message, a link or a "write to" request): offer to become the home app.
            if (!handleIntent(intent) && !takeOverGuide() && !profile.firstStepsShown()) {
                profile.markFirstStepsShown() // shown once, whatever happens next (rotation, Home key, process death)
                screen = Screen.FIRST_STEPS
            }
        } else {
            restore(savedInstanceState)
        }
        setContent {
            val contacts by contactsVm.contacts.collectAsStateWithLifecycle()
            val conversations by messagesVm.items.collectAsStateWithLifecycle()
            val thread by messagesVm.thread.collectAsStateWithLifecycle()
            val unread by messagesVm.unread.collectAsStateWithLifecycle()
            val open: MessageItem? = conversations.firstOrNull { it.threadKey == openThreadKey }
                ?: composeItem?.takeIf { it.threadKey == openThreadKey }
            val loaded by messagesVm.loaded.collectAsStateWithLifecycle()
            // "J'appelle Marie" is also said aloud, once, when the call screen opens.
            LaunchedEffect(calling) {
                // Quiet if the voice is missing: this one is not asked for, and the screen already says it.
                calling?.let { if (profile.feedbackEnabled()) speaker().speak(getString(R.string.calling, it.name)) {} }
            }
            val c = calling
            val image = viewingImage
            BackHandler(enabled = isHomeApp) {} // first, so that every screen's own Back comes before it
            CompositionLocalProvider(LocalThemeConfig provides uiConfig.theme) {
                if (image != null) {
                    BackHandler { viewingImage = null }
                    ImageViewerScreen(image, onBack = { viewingImage = null })
                } else if (c != null) {
                    BackHandler { cancelCall() }
                    CallingScreen(
                        contact = c,
                        onCancel = { cancelCall() },
                        waitMs = if (screen == Screen.HELP) HELP_WAIT_MS else CALL_WAIT_MS,
                        speaking = speaking.collectAsStateWithLifecycle().value,
                        onLaunch = {
                            calling = null
                            if (screen != Screen.HELP) screen = Screen.HOME // for help: if nobody answers, the next person is already there
                            val direct = granted(Manifest.permission.CALL_PHONE)
                            if (direct) missedCallsVm.called(c) // otherwise the dialler opens with the number, and nobody may be called in the end
                            LauncherActions.call(this, c.number, direct = direct)
                        },
                    )
                } else if (!loaded && screen in NEEDS_CONVERSATIONS) {
                    Box(Modifier.fillMaxSize()) // the conversations are being read: an empty list is not "the conversation is gone"
                } else when (screen) {
                    Screen.HOME -> {
                        val missedCall by missedCallsVm.latest.collectAsStateWithLifecycle()
                        val status = rememberHomeStatus()
                        val reminders by remindersVm.reminders.collectAsStateWithLifecycle()
                        val noted by remindersVm.noted.collectAsStateWithLifecycle()
                        val due = noted ?: remember(reminders, status.time) { ReminderTimes.due(reminders, java.time.ZonedDateTime.now()).firstOrNull() }
                        HomeScreen(
                            seniorName = seniorName,
                            unreadMessages = unread,
                            config = uiConfig,
                            status = status,
                            onSecretTap = { startActivity(Intent(this, SetupActivity::class.java)) },
                            onTile = ::onTile,
                            appInfo = ::appInfo,
                            showSetupHint = needsSetup,
                            onSetup = { screen = Screen.FIRST_STEPS },
                            missedCall = missedCall,
                            onCallBack = { callBack = it.contact },
                            onMissedCallSeen = { missedCallsVm.markSeen(it) },
                            onMissedCallUndo = { missedCallsVm.undoSeen() },
                            unreachable = rememberUnreachable(),
                            reminder = due,
                            onReminderDone = { remindersVm.done(it) },
                            onReminderUndo = { remindersVm.undo() },
                            onRepair = { if (it == Unreachable.MUTED) Reachability.repair(this, it) else { repairing = it; screen = Screen.REPAIR } },
                        )
                        callBack?.let { who ->
                            CallConfirmDialog(who, onYes = { callBack = null; calling = who }, onNo = { callBack = null })
                        }
                    }
                    Screen.REPAIR -> {
                        BackHandler { screen = Screen.HOME }
                        RepairScreen(repairing, remember(repairing) { Reachability.step(repairing, Reachability.read(this).interruptions) }, onOpen = { screen = Screen.HOME; Reachability.repair(this, repairing) }, onBack = { screen = Screen.HOME })
                    }
                    Screen.FIRST_STEPS -> {
                        BackHandler { screen = Screen.HOME }
                        val states = remember(stepsTick) { SetupStep.states(this) } // looked up again after each answer
                        FirstStepsScreen(
                            states = states,
                            next = setup.next(states),
                            restricted = remember { SetupStep.restricted(this) },
                            onAsk = { setup.ask(it) },
                            onContinue = { setup.askNext() },
                            onAppSettings = { openAppSettings() },
                            onFinish = { screen = Screen.HOME },
                        )
                    }
                    Screen.RATIONALE -> {
                        BackHandler { screen = Screen.HOME }
                        PermissionRationaleScreen(
                            onContinue = { permissions.launch(arrayOf(Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE)) },
                            onLater = { screen = Screen.HOME },
                        )
                    }
                    Screen.DENIED -> {
                        BackHandler { screen = Screen.HOME }
                        MessageScreen(R.string.permission_denied, onBack = { screen = Screen.HOME })
                    }
                    Screen.CALL -> {
                        BackHandler { screen = Screen.HOME }
                        val everybody by contactsVm.allContacts.collectAsStateWithLifecycle()
                        LaunchedEffect(Unit) { contactsVm.loadAll() } // the "Général" tab and the search need every contact
                        androidx.compose.runtime.DisposableEffect(Unit) { onDispose { contactsVm.clearAll() } } // and they are forgotten when the screen is left
                        val everybodyLoaded by contactsVm.allLoaded.collectAsStateWithLifecycle()
                        CallScreen(favorites = contacts, all = everybody, onBack = { screen = Screen.HOME }, allLoaded = everybodyLoaded, onHistory = { missedCallsVm.refresh(); screen = Screen.CALL_HISTORY }, onCall = { calling = it })
                    }
                    Screen.CALL_HISTORY -> {
                        BackHandler { screen = Screen.CALL }
                        val history by missedCallsVm.history.collectAsStateWithLifecycle()
                        CallHistoryScreen(history, System.currentTimeMillis(), onAll = { LauncherActions.callLog(this) }, onBack = { screen = Screen.CALL }, onCall = { calling = it })
                    }
                    Screen.HELP -> {
                        BackHandler { screen = Screen.HOME }
                        val helpers by contactsVm.helpers.collectAsStateWithLifecycle()
                        val people = FavoritesStore.toCall(contacts, helpers)
                        val peopleRead by contactsVm.loaded.collectAsStateWithLifecycle()
                        if (people.isEmpty() && !peopleRead && granted(Manifest.permission.READ_CONTACTS)) Box(Modifier.fillMaxSize()) // still being read
                        // Nobody to show: "Appeler" says what is missing instead of an empty screen.
                        else if (people.isEmpty()) LaunchedEffect(Unit) { openCallScreen() } else HelpScreen(people, onCall = { calling = it }, onBack = { screen = Screen.HOME })
                    }
                    Screen.APP_MISSING -> {
                        BackHandler { screen = Screen.HOME }
                        MessageScreen(R.string.tile_app_missing, onBack = { screen = Screen.HOME })
                    }
                    Screen.SMS_DENIED -> {
                        BackHandler { screen = Screen.HOME }
                        MessageScreen(R.string.sms_denied, onBack = { screen = Screen.HOME })
                    }
                    Screen.WRITE_NOT_READY -> {
                        BackHandler { screen = Screen.MESSAGES }
                        MessageScreen(R.string.write_not_ready, onBack = { screen = Screen.MESSAGES })
                    }
                    Screen.SMS_ROLE -> {
                        BackHandler { pendingWrite = false; screen = Screen.HOME }
                        SmsRoleScreen(onContinue = { setup.ask(SetupStep.SMS) }, onLater = { declineSmsRole() })
                    }
                    Screen.MESSAGES -> {
                        BackHandler { screen = Screen.HOME }
                        if (importing) MessageScreen(R.string.importing, onBack = { screen = Screen.HOME }) else MessagesScreen(
                            items = conversations,
                            nowMs = System.currentTimeMillis(),
                            onOpen = { openConversation(it) },
                            onWrite = { write() },
                            onBack = { screen = Screen.HOME },
                        )
                    }
                    Screen.PICK_RECIPIENT -> {
                        BackHandler { screen = Screen.MESSAGES }
                        val everybody by contactsVm.allContacts.collectAsStateWithLifecycle()
                        LaunchedEffect(Unit) { contactsVm.loadAll() } // the "Général" tab and the search need every contact
                        androidx.compose.runtime.DisposableEffect(Unit) { onDispose { contactsVm.clearAll() } }
                        val everybodyLoaded by contactsVm.allLoaded.collectAsStateWithLifecycle()
                        PickContactScreen(R.string.write_to_title, favorites = contacts, all = everybody, allLoaded = everybodyLoaded, onPick = { startNewConversation(it) }, onBack = { screen = Screen.MESSAGES })
                    }
                    Screen.MESSAGE -> {
                        BackHandler { closeConversation() }
                        if (open == null) {
                            LaunchedEffect(Unit) { closeConversation() } // the conversation vanished (history erased): back to the list
                        } else {
                            ConversationScreen(
                                item = open,
                                messages = thread,
                                nowMs = System.currentTimeMillis(),
                                canDictate = canDictate(),
                                notice = notice?.let { stringResource(it) },
                                onListen = { if (speaking.value) speakerInstance?.stop() else listen(thread) },
                                speaking = speaking.collectAsStateWithLifecycle().value,
                                onReply = { dictate() },
                                onBack = { closeConversation() },
                                onRetry = { failed -> if (failed.mms) retryMms(failed) else retrySms(failed) },
                                onImage = { viewingImage = it },
                                onSendPhoto = if (open.message.channel == Channel.SMS && open.canReply && SmsRole.isHeld(this)) ({ notice = null; screen = Screen.PHOTO_CHOICE }) else null,
                                onOpenWhatsApp = if (open.message.channel == Channel.WHATSAPP && !open.canReply) ({ openWhatsApp(open) }) else null,
                            )
                        }
                    }
                    Screen.PHOTO_CHOICE -> {
                        BackHandler { screen = Screen.MESSAGE }
                        if (open == null) {
                            LaunchedEffect(Unit) { closeConversation() }
                        } else {
                            PhotoChoiceScreen(
                                contact = open.displayContact,
                                known = open.contact != null,
                                canTakePhoto = packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY),
                                notice = notice?.let { stringResource(it) },
                                onTake = { takePhoto() },
                                onPick = { pickPhoto() },
                                onBack = { notice = null; screen = Screen.MESSAGE },
                            )
                        }
                    }
                    Screen.PHOTO_CONFIRM -> {
                        BackHandler { if (!sendingPhoto) notThisPhoto() }
                        val photo = photoToSend
                        if (open == null || photo == null) {
                            LaunchedEffect(Unit) { closeConversation() }
                        } else {
                            PhotoConfirmScreen(
                                contact = open.displayContact,
                                known = open.contact != null,
                                photo = photo,
                                notice = notice?.let { stringResource(it) },
                                sending = sendingPhoto,
                                onSend = { sendPhoto(open, photo) },
                                onNotThisOne = { notThisPhoto() },
                            )
                        }
                    }
                    Screen.REPLY -> {
                        val cancel = { speakerInstance?.stop(); screen = Screen.MESSAGE }
                        BackHandler { cancel() }
                        if (open == null) {
                            LaunchedEffect(Unit) { closeConversation() }
                        } else {
                            ReplyConfirmScreen(
                                item = open,
                                text = replyText,
                                directSend = SmsAccess.canSend(this) || open.message.channel == Channel.WHATSAPP,
                                whatsapp = open.message.channel == Channel.WHATSAPP,
                                onOpenWhatsApp = if (open.message.channel == Channel.WHATSAPP && notice == R.string.whatsapp_reply_failed) ({ openWhatsApp(open) }) else null,
                                isNew = thread.isEmpty(),
                                notice = notice?.let { stringResource(it) } ?: if (open.contact == null) stringResource(R.string.reply_unknown_number) else null,
                                onListen = { if (speaking.value) speakerInstance?.stop() else speakText(replyText) },
                                speaking = speaking.collectAsStateWithLifecycle().value,
                                onSend = { sendReply(open, replyText) },
                                onRedo = { dictate() },
                                onCancel = cancel,
                            )
                        }
                    }
                }
            }
        }
    }

    /** Shows [message] as the notice and tells the person with a vibration and a tone, once per failure (even if the same one repeats). */
    private fun failure(message: Int) {
        notice = message
        feedback.failed()
    }

    /** Leaving the call screen also silences "J'appelle X": nothing is said after "Annuler". */
    private fun cancelCall() {
        calling = null
        speakerInstance?.stop()
    }

    /** Back to where the person was after the process was killed. Nothing here starts a call, a photo or a message. */
    private fun restore(state: Bundle) {
        val saved = state.getString(STATE_SCREEN)?.let { name -> Screen.entries.firstOrNull { it.name == name } } ?: return
        val key = state.getString(STATE_THREAD)
        val number = state.getString(STATE_COMPOSE_NUMBER)
        if (number != null && NUMBER_FORMAT.matches(number)) {
            val contact = try { ContactsRepository(contentResolver).ownerOf(number, LauncherActions.country(this)) } catch (e: RuntimeException) { null }
            val first = StoredMessage("new", contact?.name ?: number, Channel.SMS, "", System.currentTimeMillis(), address = number)
            composeItem = MessageItem(first, contact)
        }
        replyText = state.getString(STATE_REPLY_TEXT).orEmpty()
        if (key != null) {
            openThreadKey = key
            messagesVm.select(key)
        }
        // A WhatsApp answer was confirmed against one particular notification, which did not survive: it is dictated again, never sent from here.
        val whatsapp = key?.startsWith("${Channel.WHATSAPP.wire}:") == true
        screen = when {
            saved in NEEDS_CONVERSATIONS && key == null -> Screen.MESSAGES
            saved == Screen.REPLY && (replyText.isBlank() || whatsapp) -> Screen.MESSAGE
            else -> saved
        }
    }

    override fun onResume() {
        super.onResume()
        stepsTick++ // coming back from one of Android's screens
        setup.goOn()
        seniorName = profile.name() // may have been changed in "Réglages famille"
        // Direct mode: new SMS of the phone's own messaging app are copied in (the default SMS app receives them itself).
        if (!SmsRole.isHeld(this) && SmsAccess.canRead(this)) lifecycleScope.launch(Dispatchers.IO) { runCatching { SmsComponents.syncNew(this@MainActivity) } }
        needsSetup = profile.setupHintVisible(System.currentTimeMillis(), allDone = SetupStep.states(this).values.all { it })
        SimpleNotificationListener.wake(this)
        // Made the SMS app from "Réglages famille" or from Android's own settings: the old messages are copied all the same.
        // The history is opened first: should its file be damaged, the copy must start again now, not at the next visit.
        if (SmsRole.isHeld(this)) lifecycleScope.launch {
            withContext(Dispatchers.IO) { runCatching { MessageStore.get(this@MainActivity) } }
            becameSmsApp()
        }
        loadUiConfig()
        refreshTileApps()
        missedCallsVm.refresh()
        remindersVm.refresh()
        lifecycleScope.launch { isHomeApp = withContext(Dispatchers.IO) { HomeRole.isHeld(this@MainActivity) } }
        if (granted(Manifest.permission.READ_CONTACTS)) {
            PeopleChanges.watch(this)
            contactsVm.refreshIfChanged()
            messagesVm.refreshIfChanged() // a photo may have been chosen in "Réglages famille"
        }
        val inUse = setOfNotNull(cameraTarget?.lastPathSegment, photoToSend?.lastPathSegment)
        // A picture message whose download never finished becomes "not received", with a retry, instead of waiting forever.
        lifecycleScope.launch(Dispatchers.IO) {
            val now = System.currentTimeMillis()
            // Tidying up: a phone with no room left refuses it, and the home screen must open all the same.
            runCatching {
                // Here and not only at the start: the home screen may live for weeks, and a camera original must not.
                MmsFiles(this@MainActivity).cleanOldTransfers(now - STALE_TRANSFER_MS, keep = inUse)
                MessageStore.get(this@MainActivity).apply {
                    expireStaleDownloads(now - STALE_DOWNLOAD_MS)
                    expireStaleSends(now - STALE_DOWNLOAD_MS, smsOlderThanMs = now - STALE_SMS_MS)
                }
            }
        }
    }

    override fun onPause() {
        super.onPause()
        callBack = null
        calling = null // never place a call after the screen went off or another app came to the front
        speakerInstance?.stop()
    }

    override fun onDestroy() {
        speakerInstance?.shutdown()
        feedback.release()
        super.onDestroy()
    }

    /** The Home button (launchMode singleTask) returns to the home screen; a notification or an `sms:` link goes where it says. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        // Another app cannot interrupt a call being placed with a "write to" request.
        if (calling != null && isWriteRequest(intent)) return
        calling = null
        callBack = null
        // Android opens its new home app by itself, and the Home key is how one leaves its settings: the family's guide goes on from there.
        if (screen == Screen.FIRST_STEPS && setup.waiting && !isWriteRequest(intent)) return
        if (intent.action == Intent.ACTION_MAIN && takeOverGuide()) {
            leaveConversation()
            return
        }
        if (!handleIntent(intent)) {
            leaveConversation()
            screen = Screen.HOME
        }
    }

    /** Returns true when the intent asked for something specific (and we moved there). */
    private fun handleIntent(intent: Intent?): Boolean {
        intent ?: return false
        if (intent.action == MessageNotifier.ACTION_OPEN_MESSAGES) {
            screen = Screen.MESSAGES
            return true
        }
        val uri = intent.data
        if (isWriteRequest(intent) && uri != null) {
            // From another app or a link: never trusted. A real number only, and a text prefilled only for someone the person knows:
            // an app must not be able to put "OUI" to a premium number one tap away from being sent.
            val number = Uri.decode(uri.schemeSpecificPart).substringBefore('?').trim()
            if (number.isBlank() || !NUMBER_FORMAT.matches(number) || !isDialable(number)) return false
            val known = try {
                ContactsRepository(contentResolver).ownerOf(number, LauncherActions.country(this)) // exactly theirs, not one that ends the same way
            } catch (e: RuntimeException) {
                null
            }
            val body = if (known == null) "" else (intent.getStringExtra("sms_body") ?: intent.getStringExtra(Intent.EXTRA_TEXT))?.trim().orEmpty().take(SmsSender.MAX_CHARS)
            startConversationWithNumber(number, body, known) // a stranger whose number looks like a relative's never gets their face
            return true
        }
        return false
    }

    private fun isWriteRequest(intent: Intent) =
        (intent.action == Intent.ACTION_SENDTO || intent.action == Intent.ACTION_SEND) && intent.data?.scheme in SMS_SCHEMES

    private fun onTile(tile: TileConfig) = when (tile.action) {
        TileAction.CALL -> openCallScreen()
        TileAction.MESSAGES -> openMessages()
        TileAction.CAMERA -> LauncherActions.camera(this)
        TileAction.GALLERY -> LauncherActions.gallery(this)
        TileAction.HELP -> screen = Screen.HELP // when there is nobody to show, that screen hands over to "Appeler"
        TileAction.APP -> openApp(tile.app)
    }

    /** Opens the app behind an "app" tile; if it is gone, a plain message instead of nothing happening. */
    private fun openApp(packageName: String?) {
        val intent = packageName?.let { InstalledApps.launchIntent(packageManager, it) }
        if (intent == null) {
            screen = Screen.APP_MISSING
            return
        }
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            screen = Screen.APP_MISSING
        }
    }

    /** Read again only when the family changed it. The first time it is read here and now, so the first drawing has the right colours and tiles. */
    private fun loadUiConfig() {
        val stamp = uiConfigStore.stamp()
        if (stamp == uiConfigStamp) return
        uiConfigStamp = stamp
        uiConfig = uiConfigStore.load()
        applyWindowTheme(uiConfig.theme)
    }

    private var appInfos by mutableStateOf<Map<String, AppInfo?>>(emptyMap())

    /** Names and icons of the app tiles, drawn off the main thread at each return (an app may have been installed or removed); the previous ones stay on screen meanwhile. */
    private fun refreshTileApps() {
        val packages = uiConfig.home.tiles.mapNotNull { it.app }.distinct()
        if (packages.isEmpty()) return
        val known = appInfos
        lifecycleScope.launch { appInfos = withContext(Dispatchers.IO) { packages.associateWith { InstalledApps.info(packageManager, it, known[it]) } } }
    }

    /** Null only when the app is known to be gone. */
    private fun appInfo(packageName: String): AppInfo? = if (packageName in appInfos) appInfos[packageName] else AppInfo.Loading

    // ---- SMS role ----

    // Also in the direct mode of the test builds: only the SMS app receives picture messages.
    private fun shouldOfferSmsRole() =
        !SmsRole.isHeld(this) && !profile.smsRoleDeclined() && !smsRoleLater && SmsRole.requestIntent(this) != null

    private fun openMessages() {
        screen = if (shouldOfferSmsRole()) Screen.SMS_ROLE else Screen.MESSAGES
    }

    /**
     * Not the SMS app. Test builds fall back on the direct mode (SMS permissions alone). The Play build never asks for SMS permissions
     * without the role (Play policy): messages keep arriving through notifications, and writing says it is not ready yet.
     */
    private fun withoutSmsRole() {
        if (BuildConfig.SMS_DIRECT_MODE_OFFERED) {
            requestSmsPermissions()
            return
        }
        screen = if (pendingWrite) Screen.WRITE_NOT_READY else Screen.MESSAGES
        pendingWrite = false
    }

    /** Asks for the two SMS permissions; the answer arrives in [onSmsPermissionsAnswered]. Nothing to ask when they are already given. */
    private fun requestSmsPermissions() {
        if (SmsAccess.direct(this)) {
            onSmsPermissionsAnswered()
            return
        }
        smsPermissions.launch(arrayOf(Manifest.permission.READ_SMS, Manifest.permission.SEND_SMS, Manifest.permission.RECEIVE_SMS))
    }

    private fun onSmsPermissionsAnswered() {
        val write = pendingWrite
        pendingWrite = false
        if (!SmsAccess.canRead(this) && !SmsAccess.canSend(this)) {
            screen = Screen.SMS_DENIED // said plainly: an empty list would look like "nothing happened"
            return
        }
        if (SmsAccess.canRead(this)) {
            importing = !profile.smsImported() // the first copy of the old messages can take a moment
            lifecycleScope.launch {
                val ok = withContext(Dispatchers.IO) { runCatching { SmsComponents.syncNew(this@MainActivity) }.isSuccess }
                if (ok) profile.markSmsImported() // a failed copy is tried again at the next opening
                importing = false
                feedback.sent()
            }
        }
        screen = if (write && SmsAccess.direct(this)) Screen.PICK_RECIPIENT else Screen.MESSAGES
    }

    private fun declineSmsRole() {
        smsRoleLater = true // not remembered: the family can still choose it later, and it is offered again next time the app starts
        pendingWrite = false
        screen = Screen.MESSAGES
    }

    /** Simple is the SMS app: copies the phone's old messages, once. Does nothing when that is done or under way. */
    private fun becameSmsApp() {
        // The role without the permission (taken back in Android's settings) reads nothing: that must not count as "all copied".
        if (profile.smsImported() || importing || !granted(Manifest.permission.READ_SMS)) return
        importing = true
        lifecycleScope.launch {
            val ok = withContext(Dispatchers.IO) {
                try {
                    SmsComponents.importer(this@MainActivity).importAll()
                    SmsComponents.markHistoryCopied(this@MainActivity)
                    true
                } catch (e: RuntimeException) {
                    false // try again next time: the history is only copied, never moved
                }
            }
            if (ok) profile.markSmsImported()
            importing = false
            messagesVm.refresh()
        }
    }

    private fun onSmsRoleAnswered(held: Boolean) {
        profile.setSmsRoleDeclined(!held)
        if (held) becameSmsApp()
        if (screen == Screen.FIRST_STEPS) return // the guide goes on by itself
        if (held) {
            if (Build.VERSION.SDK_INT >= 33 && !granted(Manifest.permission.POST_NOTIFICATIONS)) {
                notificationsPermission.launch(Manifest.permission.POST_NOTIFICATIONS) // so new messages can be announced
            }
        } else {
            // Android did not make us the SMS app (refused, or no dialog on this phone).
            withoutSmsRole()
            return
        }
        screen = if (pendingWrite && SmsAccess.direct(this)) Screen.PICK_RECIPIENT else Screen.MESSAGES
        pendingWrite = false
    }

    // ---- Messages ----

    private fun openConversation(item: MessageItem) {
        notice = null
        composeItem = null
        openThreadKey = item.threadKey
        messagesVm.select(item.threadKey)
        screen = Screen.MESSAGE
    }

    /** Leaves the open conversation, reading what was received in it. */
    private fun leaveConversation() {
        speakerInstance?.stop() // the voice does not outlive the conversation it reads
        openThreadKey?.let { messagesVm.markThreadRead(it) }
        replyText = "" // a draft does not outlive its conversation (nor the state Android keeps for us)
        openThreadKey = null
        composeItem = null
        discardTransferPhoto(photoToSend)
        photoToSend = null
        sendingPhoto = false
        messagesVm.select(null)
    }

    private fun closeConversation() {
        leaveConversation()
        screen = Screen.MESSAGES
    }

    private fun write() {
        when {
            SmsAccess.direct(this) -> screen = Screen.PICK_RECIPIENT
            // Neither the SMS role nor the SMS permissions yet: ask here (it may have been refused once) instead of sending the person to another app.
            SmsRole.requestIntent(this) != null -> {
                profile.setSmsRoleDeclined(false)
                smsRoleLater = false
                pendingWrite = true
                screen = Screen.SMS_ROLE
            }
            // Never another app: say plainly that this is still being set up by the family.
            else -> screen = Screen.WRITE_NOT_READY
        }
    }

    private fun startNewConversation(contact: Contact) = startConversationWithNumber(contact.textNumber, "", contact)

    private fun startConversationWithNumber(number: String, body: String, contact: Contact?) {
        val name = contact?.name ?: number
        val first = StoredMessage("new", name, Channel.SMS, "", System.currentTimeMillis(), address = number)
        val item = MessageItem(first, contact)
        notice = null
        composeItem = item
        openThreadKey = item.threadKey
        messagesVm.select(item.threadKey)
        if (body.isNotEmpty()) {
            replyText = body
            screen = Screen.REPLY
        } else {
            screen = Screen.MESSAGE // the big "Dire mon message" button starts the microphone, never a surprise
        }
    }

    /** The answer goes through WhatsApp's own "Répondre" notification action: the message stays a WhatsApp message. */
    private fun sendWhatsAppReply(item: MessageItem, text: String) {
        if (sendingReply) return // a second touch must not send it twice
        sendingReply = true
        try {
            if (!ReplyRegistry.reply(this, item.threadKey, text, expectedKey = replyTargetKey)) {
                // Either the conversation changed since it was confirmed, or WhatsApp's notification is gone/refused: say which.
                notice = if (ReplyRegistry.currentKey(item.threadKey) != replyTargetKey && ReplyRegistry.canReply(item.threadKey)) R.string.whatsapp_changed
                else R.string.whatsapp_reply_failed
                return
            }
        } finally {
            sendingReply = false
        }
        notice = R.string.whatsapp_sent
        feedback.sent()
        screen = Screen.MESSAGE
        lifecycleScope.launch(Dispatchers.IO) {
            MessageStore.get(this@MainActivity).add(
                StoredMessage(
                    "wa-out-${java.util.UUID.randomUUID()}", item.message.from, Channel.WHATSAPP, text.trim(), System.currentTimeMillis(),
                    read = true, outgoing = true, status = MessageStatus.HANDED_OFF, // given to WhatsApp, which does not report back
                ),
            )
        }
    }

    /** On the conversation with this very person when their number is known: nobody has to look for it in WhatsApp's list. */
    private fun openWhatsApp(item: MessageItem) {
        if (!LauncherActions.whatsApp(this, item.contact?.textNumber)) notice = R.string.whatsapp_missing
    }

    private fun sendReply(item: MessageItem, text: String) {
        if (item.message.channel == Channel.WHATSAPP) {
            sendWhatsAppReply(item, text)
            return
        }
        val number = item.replyNumber
        if (number == null) {
            failure(R.string.number_invalid) // stay on the confirmation, with the text still there
            return
        }
        if (!SmsAccess.canSend(this)) {
            LauncherActions.smsDraft(this, number, text)
            closeConversation()
            return
        }
        // Leave the confirmation at once so a second touch cannot send twice; the message shows up with "Envoi en cours…".
        notice = null
        screen = Screen.MESSAGE
        lifecycleScope.launch {
            val result = try {
                withContext(Dispatchers.IO) { SmsComponents.sender(this@MainActivity).send(number, text, item.message.from) }
            } catch (e: RuntimeException) {
                null // the storage refused (no room left): nothing was sent
            }
            if (result is SendResult.Started) {
                tellOutcome(result.messageId)
            } else {
                // Nothing was stored: go back to the confirmation with the text, instead of losing what was dictated.
                replyText = text
                failure(R.string.send_failed)
                screen = Screen.REPLY
            }
        }
    }

    /** "Réessayer" under a text that did not leave: to the number it was meant for, in place of the one that failed. */
    private fun retrySms(message: StoredMessage) {
        val number = message.address
        if (number == null || !SmsAccess.canSend(this)) {
            if (number != null) LauncherActions.smsDraft(this, number, message.text)
            return
        }
        notice = null
        lifecycleScope.launch {
            // The storage may refuse (no room left): the message then stays "not sent".
            val result = withContext(Dispatchers.IO) { runCatching { SmsComponents.retry(this@MainActivity).retry(message.id) } }
            val started = result.getOrNull() as? SendResult.Started
            if (started != null) tellOutcome(started.messageId) else if (result.isFailure || result.getOrNull() != null) failure(R.string.send_failed)
        }
    }

    /** The tone and the vibration say what really happened: "sent" only once the phone network took the message, not when it is handed over. */
    private fun tellOutcome(messageId: String) {
        lifecycleScope.launch {
            val status = withTimeoutOrNull(OUTCOME_WAIT_MS) {
                withContext(Dispatchers.IO) { MessageStore.get(this@MainActivity) }.messages
                    .mapNotNull { list -> list.firstOrNull { it.id == messageId }?.status }
                    .first { it != MessageStatus.SENDING }
            }
            if (status == MessageStatus.FAILED || status == null) if (notice == R.string.photo_on_the_way) notice = null // the message itself says how it goes
            if (status == MessageStatus.FAILED) feedback.failed() else if (status != null) feedback.sent()
        }
    }

    /** Reads what was received and not opened yet in the open conversation. Only ever from a button press: nothing is read aloud on its own. */
    private fun listen(thread: List<StoredMessage>) {
        val words = ReadAloud.Words(
            photo = getString(R.string.message_photo), sensitive = getString(R.string.message_sensitive),
            receiving = getString(R.string.mms_receiving), notReceived = getString(R.string.mms_failed),
        )
        ReadAloud.text(thread, words)?.let(::speakText)
    }

    private fun speakText(text: String) {
        speaker().ensureAudible()
        speaker().speak(text) { Toast.makeText(this, R.string.listen_unavailable, Toast.LENGTH_LONG).show() }
    }

    private fun dictationIntent() = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR")
        .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true) // a request: the system service may still use its servers (ADR 0004)
        .putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.dictate_prompt))

    private fun canDictate() = dictationIntent().resolveActivity(packageManager) != null

    private fun dictate() {
        try {
            dictation.launch(dictationIntent())
        } catch (e: ActivityNotFoundException) {
            notice = R.string.dictate_unavailable
        }
    }

    /** A picture we could not receive is downloaded again; one we could not send is sent again from the copy we kept. */
    private fun retryMms(message: StoredMessage) {
        notice = null
        lifecycleScope.launch {
            val asked = withContext(Dispatchers.IO) {
                runCatching { if (message.outgoing) MmsComponents.sender(this@MainActivity).retry(message.id) else MmsComponents.inbox(this@MainActivity).retry(message.id) }
            }
            if (asked.isFailure) feedback.failed() else if (message.outgoing) tellOutcome(message.id)
        }
    }

    private fun takePhoto() {
        val files = MmsFiles(this)
        val file = try {
            files.newTransferFile() // a short-lived private file: the picture never lands in the gallery
        } catch (e: java.io.IOException) {
            failure(R.string.photo_send_failed)
            return
        }
        val target = files.uriFor(file)
        cameraTarget = target
        notice = null
        try {
            takePicture.launch(target)
        } catch (e: ActivityNotFoundException) {
            cameraTarget = null
            files.deleteQuietly(file)
            notice = R.string.app_missing // shown on the choice screen
        }
    }

    private fun pickPhoto() {
        notice = null
        try {
            pickPicture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        } catch (e: ActivityNotFoundException) {
            notice = R.string.app_missing
        }
    }

    /** "Pas cette photo": the picture is dropped (and the camera's original file deleted) and the person chooses again. */
    private fun notThisPhoto() {
        discardTransferPhoto(photoToSend)
        photoToSend = null
        notice = null
        screen = Screen.PHOTO_CHOICE
    }

    /** The camera writes the full-resolution original (with its GPS position) into one of our temporary files: delete it as soon as it is of no use. */
    private fun discardTransferPhoto(uri: Uri?) {
        if (uri == null || uri.authority != MmsFiles.authority(this)) return
        val files = MmsFiles(this)
        uri.lastPathSegment?.let { files.deleteQuietly(files.transferFile(it)) }
    }

    private fun sendPhoto(item: MessageItem, photo: Uri) {
        val number = item.replyNumber ?: return
        if (sendingPhoto) return // a second touch while it goes must not send it twice
        sendingPhoto = true
        notice = null
        lifecycleScope.launch {
            val result = try {
                withContext(Dispatchers.IO) { MmsComponents.sender(this@MainActivity).send(number, item.message.from, photo) }
            } catch (e: RuntimeException) {
                MmsSendResult.Unreadable
            }
            sendingPhoto = false
            if (result is MmsSendResult.Started) {
                discardTransferPhoto(photo)
                photoToSend = null
                notice = R.string.photo_on_the_way
                tellOutcome(result.messageId)
                screen = Screen.MESSAGE // the picture appears in the conversation, "Envoi en cours…"
            } else {
                failure(R.string.photo_send_failed) // stay on the confirmation: send again, or choose another picture
            }
        }
    }

    private fun openCallScreen() {
        screen = when {
            granted(Manifest.permission.READ_CONTACTS) -> Screen.CALL
            // After a refusal Android may no longer show its dialog: do not loop on a button that does nothing.
            profile.contactsAsked() -> Screen.DENIED
            else -> Screen.RATIONALE
        }
    }

    private fun granted(permission: String) =
        ContextCompat.checkSelfPermission(this, permission) == PackageManager.PERMISSION_GRANTED

    private companion object {
        /** The copy of this screen whose guide is waiting for an answer from Android; see [takeOverGuide]. */
        private var guide: WeakReference<MainActivity>? = null

        const val STATE_CAMERA_FILE = "camera_file"
        const val STATE_SCREEN = "screen"
        const val STATE_THREAD = "thread_key"
        const val STATE_COMPOSE_NUMBER = "compose_number"
        private val NUMBER_FORMAT = Regex("[0-9+ ()./-]{1,30}")
        const val STATE_REPLY_TEXT = "reply_text"
        private val NEEDS_CONVERSATIONS = setOf(Screen.MESSAGE, Screen.REPLY, Screen.PHOTO_CHOICE, Screen.PHOTO_CONFIRM)
        const val STALE_TRANSFER_MS = 20 * 60 * 1000L
        const val PEOPLE_CHANGES_PAUSE_MS = 500L
        const val STALE_DOWNLOAD_MS = 10 * 60 * 1000L

        /** A text may wait for the network much longer than a picture. */
        const val STALE_SMS_MS = 60 * 60 * 1000L
        const val OUTCOME_WAIT_MS = 2 * 60 * 1000L
        val SMS_SCHEMES = setOf("sms", "smsto") // mms:/mmsto: once MMS are handled
    }
}
