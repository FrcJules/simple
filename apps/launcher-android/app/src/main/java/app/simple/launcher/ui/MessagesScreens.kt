package app.simple.launcher.ui

import androidx.compose.runtime.LaunchedEffect
import app.simple.launcher.messages.ReadAloud
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.foundation.layout.RowScope
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.derivedStateOf
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.foundation.BorderStroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.BrokenImage
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Sms
import androidx.compose.material.icons.filled.StopCircle
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Badge
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import java.io.File
import app.simple.launcher.R
import app.simple.launcher.messages.AgoUnit
import app.simple.launcher.messages.MessageItem
import app.simple.launcher.messages.MessageStatus
import app.simple.launcher.messages.StoredMessage
import app.simple.launcher.messages.ago

@Composable
private fun agoText(thenMs: Long, nowMs: Long): String {
    val a = ago(thenMs, nowMs)
    val res = LocalContext.current.resources
    return when {
        a.unit == AgoUnit.NOW -> stringResource(R.string.ago_now)
        a.unit == AgoUnit.MINUTES -> res.getString(if (a.count == 1) R.string.ago_minute else R.string.ago_minutes, a.count)
        a.unit == AgoUnit.HOURS -> res.getString(if (a.count == 1) R.string.ago_hour else R.string.ago_hours, a.count)
        else -> res.getString(if (a.count == 1) R.string.ago_day else R.string.ago_days, a.count)
    }
}

@Composable
fun MessagesScreen(
    items: List<MessageItem>,
    nowMs: Long,
    onOpen: (MessageItem) -> Unit,
    onWrite: () -> Unit,
    onBack: () -> Unit,
) {
    SimpleTheme {
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(stringResource(R.string.messages_title), fontSize = 32.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            if (items.isEmpty()) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Text(stringResource(R.string.messages_empty), fontSize = 28.sp, textAlign = TextAlign.Center)
                }
            } else {
                val list = rememberLazyListState()
                LazyColumn(Modifier.weight(1f), state = list, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(items, key = { it.message.id }) { MessageRow(it, nowMs, onOpen) }
                }
                ScrollArrows(list) { list.layoutInfo.viewportSize.height }
            }
            SecondaryButton(onClick = onWrite, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
                IconLabel(Icons.Filled.Sms, stringResource(R.string.messages_write), SimpleType.Button)
            }
            BackButton(onBack)
        }
    }
}

@Composable
private fun preview(item: MessageItem): String {
    val m = item.message
    val text = when {
        m.mms && !m.outgoing && m.status == MessageStatus.SENDING -> return stringResource(R.string.mms_receiving)
        m.mms && !m.outgoing && m.status == MessageStatus.FAILED -> return stringResource(R.string.mms_failed)
        m.text.isBlank() && m.attachments.isNotEmpty() -> stringResource(R.string.message_photo)
        else -> m.text
    }
    return when {
        m.sensitive -> stringResource(R.string.message_sensitive)
        m.outgoing -> stringResource(R.string.message_you, text)
        else -> text
    }
}

@Composable
private fun MessageRow(item: MessageItem, nowMs: Long, onOpen: (MessageItem) -> Unit) {
    val unread = item.unread > 0
    val scheme = MaterialTheme.colorScheme
    // Two clearly different cards. Something new: a solid dark card with light text, a count on the picture and the words
    // "N nouveaux messages". Already read: a plain card with a thin outline. The difference never rests on the tint alone.
    Card(
        Modifier.fillMaxWidth().clickable(role = Role.Button) { onOpen(item) }.semantics(mergeDescendants = true) {},
        colors = if (unread) CardDefaults.cardColors(containerColor = scheme.primary, contentColor = scheme.onPrimary)
        else CardDefaults.cardColors(containerColor = scheme.surface, contentColor = scheme.onSurface),
        border = if (unread) null else BorderStroke(2.dp, scheme.outline),
    ) {
        Row(Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Box {
                Avatar(item.displayContact, Modifier.size(80.dp), initialSize = 40.sp)
                if (unread) {
                    // Over the picture's corner, clear of the letter, and within the card's margin (never cut); hidden from TalkBack, the words say the number once.
                    Box(
                        Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-8).dp).clip(CircleShape).background(scheme.onPrimary).defaultMinSize(32.dp, 32.dp)
                            .clearAndSetSemantics {},
                        contentAlignment = Alignment.Center,
                    ) { Text("${item.unread}", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = scheme.primary, modifier = Modifier.padding(horizontal = 6.dp)) }
                }
            }
            Column(Modifier.weight(1f)) {
                Text(item.message.from, fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis)
                // In large letters one message filled the whole list: the badge already says how many.
                val large = LocalDensity.current.fontScale >= 1.3f
                if (unread) Text(if (large) stringResource(R.string.message_new) else pluralStringResource(R.plurals.message_new_count, item.unread, item.unread), fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text(preview(item), fontSize = 24.sp, maxLines = if (large) 2 else 3, overflow = TextOverflow.Ellipsis)
                // Without this, a message that never left looks sent.
                if (item.message.outgoing && item.message.status == MessageStatus.FAILED) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.ErrorOutline, contentDescription = null, modifier = Modifier.size(iconSizeFor(SimpleType.Body)))
                        Text(stringResource(R.string.status_failed), fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    }
                }
                Text(agoText(item.message.receivedAtMs, nowMs), fontSize = 24.sp)
            }
        }
    }
}

@Composable
fun ConversationScreen(
    item: MessageItem,
    messages: List<StoredMessage>,
    nowMs: Long,
    canDictate: Boolean,
    notice: String?,
    onListen: () -> Unit,
    onReply: () -> Unit,
    onBack: () -> Unit,
    onRetry: (StoredMessage) -> Unit = {},
    onImage: (String) -> Unit = {},
    onSendPhoto: (() -> Unit)? = null,
    onOpenWhatsApp: (() -> Unit)? = null,
    /** Something is being read aloud: [onListen] then stops it. */
    speaking: Boolean = false,
) {
    SimpleTheme {
        // The height really left to this screen (not the device's, which may count the system bars): decides the action height.
        BoxWithConstraints(Modifier.fillMaxSize()) {
            // Also with a large system font: the messages then need every line they can get.
            val short = maxHeight < SHORT_SCREEN || LocalDensity.current.fontScale >= 1.5f
            val actionHeight = if (short) 72.dp else 88.dp
            val list = remember(item.threadKey) { LazyListState() }
            // The list keeps its place when a message is added, which left it out of view: ours is shown at once, theirs unless older ones are being read.
            val newest = messages.lastOrNull()
            LaunchedEffect(newest?.id) { if (newest != null && (newest.outgoing || list.firstVisibleItemIndex <= 1)) list.scrollToItem(0) }
            Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    // Compact on purpose: the messages need the height (a 360 × 640 dp phone showed only one and a half).
                    Avatar(item.displayContact, Modifier.size(56.dp), initialSize = 28.sp)
                    Text(item.message.from, fontSize = 28.sp, fontWeight = FontWeight.Bold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).semantics { heading() })
                    if (short) OlderArrow(list) // beside the name: a row of its own would leave no room to read
                }
                // Newest at the bottom, anchored there: a new message never makes the list jump while someone reads further up.
                if (!short) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) { HistoryButtons(list) }
                Box(Modifier.weight(1f).fillMaxWidth()) {
                    LazyColumn(Modifier.fillMaxSize(), state = list, reverseLayout = true, verticalArrangement = Arrangement.spacedBy(10.dp, Alignment.Bottom)) {
                        items(messages.asReversed(), key = { it.id }) { Bubble(it, item.message.from, nowMs, onRetry, onImage) }
                    }
                    if (short) NewerArrow(list, Modifier.align(Alignment.BottomEnd))
                }
                if (notice != null) Text(notice, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                if (onOpenWhatsApp != null) {
                    // The WhatsApp notification (our only way in) is gone: say so, and offer the one thing that works.
                    Text(stringResource(R.string.whatsapp_open_hint), fontSize = 24.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    // The only action that works here: a filled button, with an "opens another app" icon (not an SMS icon).
                    Button(onClick = onOpenWhatsApp, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
                        IconLabel(Icons.AutoMirrored.Filled.OpenInNew, stringResource(R.string.whatsapp_open))
                    }
                }
                val canListen = ReadAloud.possible(messages) // a picture alone has nothing to read
                val canWrite = item.canReply && canDictate
                var heard by remember { mutableStateOf(false) }
                // Fixed places (Écouter left, Répondre right); only the emphasis moves: listen first while something new waits.
                val listenIsMain = canListen && (speaking || !heard && (item.unread > 0 || !canWrite))
                if (item.canReply && !canDictate) {
                    Text(stringResource(R.string.dictate_unavailable), fontSize = 24.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                }
                if (canListen || canWrite) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        if (canListen) ListenButton(settled(speaking) { heard = true; onListen() }, speaking = speaking, main = listenIsMain, height = actionHeight, modifier = Modifier.weight(1f))
                        if (canWrite) ReplyButton(onReply, main = !listenIsMain, isNew = messages.isEmpty(), height = actionHeight, modifier = Modifier.weight(1f))
                    }
                }
                if (onSendPhoto != null) {
                    SecondaryButton(onClick = onSendPhoto, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)) { IconLabel(Icons.Filled.PhotoCamera, stringResource(R.string.photo_send)) }
                }
                BackButton(onBack)
            }
        }
    }
}

/**
 * Moves through a conversation longer than the screen without knowing the scrolling gesture. Absent when everything is in view; each
 * button is there only when it leads somewhere, and keeps its side.
 */
@Composable
private fun RowScope.HistoryButtons(list: LazyListState) {
    val (older, newer) = historyBeyond(list)
    if (!older && !newer) return
    val scope = rememberCoroutineScope()
    val place = Modifier.weight(1f).heightIn(min = 64.dp)
    if (older) SecondaryButton({ scope.launch { list.showOlder() } }, place, contentPadding = PAIR_BUTTON_PADDING) { IconLabel(Icons.Filled.ArrowUpward, stringResource(R.string.history_older)) } else Spacer(place)
    if (newer) SecondaryButton({ scope.launch { list.showNewest() } }, place, contentPadding = PAIR_BUTTON_PADDING) { IconLabel(Icons.Filled.ArrowDownward, stringResource(R.string.history_newer)) } else Spacer(place)
}

/** On a small screen: the arrow alone, beside the name. It never moves, so touching it again and again goes on upwards. */
@Composable
private fun OlderArrow(list: LazyListState) {
    val (older, newer) = historyBeyond(list)
    if (!older && !newer) return
    val scope = rememberCoroutineScope()
    val label = stringResource(R.string.history_older)
    if (!older) Spacer(Modifier.size(64.dp))
    else SecondaryButton({ scope.launch { list.showOlder() } }, Modifier.size(64.dp).semantics { contentDescription = label }, contentPadding = PaddingValues(0.dp)) { Icon(Icons.Filled.ArrowUpward, contentDescription = null, modifier = Modifier.size(36.dp)) }
}

/** On a small screen: back to the newest message, over the corner of the list, where messaging apps put it. Filled: it lies on the messages. */
@Composable
private fun NewerArrow(list: LazyListState, modifier: Modifier) {
    val (_, newer) = historyBeyond(list)
    if (!newer) return
    val scope = rememberCoroutineScope()
    val label = stringResource(R.string.history_newer)
    Button({ scope.launch { list.showNewest() } }, modifier.size(64.dp).semantics { contentDescription = label }, contentPadding = PaddingValues(0.dp)) { Icon(Icons.Filled.ArrowDownward, contentDescription = null, modifier = Modifier.size(36.dp)) }
}

/** Whether there are older and newer messages out of view. The list is laid out from the bottom: "forward" goes up. */
@Composable
private fun historyBeyond(list: LazyListState): Pair<Boolean, Boolean> {
    val older by remember(list) { derivedStateOf { list.canScrollForward } }
    val newer by remember(list) { derivedStateOf { list.canScrollBackward } }
    return older to newer
}

/** A little less than a screen, so the last line read stays in view. */
private suspend fun LazyListState.showOlder() = animateScrollBy(layoutInfo.viewportSize.height * 0.8f)

private suspend fun LazyListState.showNewest() = animateScrollToItem(0)

/**
 * One message. Direction is not carried by colour alone: ours sit on the right, theirs on the left, and the author's name is
 * written in bold on the time line of every bubble ("Marie il y a 40 minutes", "Vous il y a 5 minutes", then "Bien arrivé").
 * The whole bubble is one stop for TalkBack; its buttons and pictures stay separate.
 */
@Composable
private fun Bubble(m: StoredMessage, otherName: String, nowMs: Long, onRetry: (StoredMessage) -> Unit, onImage: (String) -> Unit) {
    var revealed by remember(m.id) { mutableStateOf(false) }
    val masked = m.sensitive && !revealed
    val receiving = m.mms && !m.outgoing && m.status == MessageStatus.SENDING // still downloading
    val notArrived = m.mms && !m.outgoing && m.status == MessageStatus.FAILED // download failed: can be retried
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.outgoing) Arrangement.End else Arrangement.Start) {
        Card(
            modifier = Modifier.fillMaxWidth(0.88f).semantics(mergeDescendants = true) {}.then(if (masked) Modifier.clickable(role = Role.Button) { revealed = true } else Modifier),
            colors = CardDefaults.cardColors(containerColor = if (m.outgoing) colors.primaryContainer else colors.surfaceContainerHighest),
        ) {
            Column(Modifier.padding(12.dp)) {
                val body = when {
                    receiving -> stringResource(R.string.mms_receiving)
                    notArrived -> stringResource(R.string.mms_failed)
                    masked -> stringResource(R.string.message_sensitive) + "\n" + stringResource(R.string.message_sensitive_tap)
                    else -> m.text
                }
                if (receiving || notArrived) {
                    // A picture is understood faster than a sentence: a spinner while it comes, a broken picture when it did not.
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (receiving) CircularProgressIndicator(Modifier.size(40.dp)) else Icon(Icons.Filled.BrokenImage, contentDescription = null, modifier = Modifier.size(40.dp))
                        Text(body, fontSize = 28.sp)
                    }
                } else if (body.isNotBlank()) {
                    Text(body, fontSize = 28.sp)
                }
                if (!receiving && !notArrived && !masked) {
                    val total = m.attachments.size
                    m.attachments.forEachIndexed { i, a ->
                        AsyncImage(
                            model = File(a.path),
                            contentDescription = if (total > 1) stringResource(R.string.message_photo_n, i + 1, total) else stringResource(R.string.message_photo),
                            contentScale = ContentScale.Fit,
                            error = rememberVectorPainter(Icons.Filled.BrokenImage), // missing or unreadable file: never a blank hole
                            modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp, max = 260.dp).padding(vertical = 4.dp)
                                .clickable(role = Role.Button) { onImage(a.path) },
                        )
                    }
                    if (total > 0) Text(stringResource(R.string.photo_tap_to_enlarge), fontSize = 24.sp)
                }
                // Who and when: the same place for both directions, the author in bold. Each part is a block of its own, so a line only
                // ever breaks between them; then, for ours, how it went on its own line.
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (m.outgoing) stringResource(R.string.message_you_label) else otherName, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text(agoText(m.receivedAtMs, nowMs), fontSize = 24.sp)
                }
                val status = if (m.outgoing) statusText(m.status) else null
                if (status != null) Text(status, fontSize = 24.sp, fontWeight = if (m.status == MessageStatus.FAILED) FontWeight.Bold else FontWeight.Normal)
                if ((m.outgoing && m.status == MessageStatus.FAILED) || notArrived) {
                    Spacer(Modifier.height(8.dp))
                    Button(onClick = { onRetry(m) }, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
                        IconLabel(Icons.Filled.Refresh, stringResource(if (notArrived) R.string.mms_retry else R.string.message_retry))
                    }
                }
            }
        }
    }
}

@Composable
private fun statusText(status: MessageStatus): String? = when (status) {
    MessageStatus.SENDING -> stringResource(R.string.status_sending)
    MessageStatus.SENT -> stringResource(R.string.status_sent)
    MessageStatus.DELIVERED -> stringResource(R.string.status_delivered)
    MessageStatus.HANDED_OFF -> stringResource(R.string.status_handed_off)
    MessageStatus.FAILED -> stringResource(R.string.status_failed)
    MessageStatus.NONE -> null
}

/** Icon above the label: two of these share a row, and a label such as "Répondre" must never be split across lines. */
@Composable
internal fun StackedLabel(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(iconSizeFor(SimpleType.Body)))
        FitText(label, fontSize = 24.sp)
    }
}

/** Below this height left to the conversation, Écouter / Répondre are 72 dp (still above the 64 dp minimum) instead of 88 dp. */
private val SHORT_SCREEN = 700.dp

/** Two of these buttons share a row: narrow side padding leaves the label room to fit without breaking a word. */
private val PAIR_BUTTON_PADDING = PaddingValues(horizontal = 8.dp, vertical = 8.dp)

/** The same place reads and stops: whoever is surprised by the voice finds the button under the finger. */
@Composable
private fun ListenLabel(speaking: Boolean) =
    StackedLabel(if (speaking) Icons.Filled.StopCircle else Icons.Filled.VolumeUp, stringResource(if (speaking) R.string.message_listen_stop else R.string.message_listen))

@Composable
private fun ListenButton(onClick: () -> Unit, speaking: Boolean, main: Boolean, height: Dp, modifier: Modifier = Modifier) {
    val content: @Composable () -> Unit = { ListenLabel(speaking) }
    if (main) Button(onClick = onClick, modifier = modifier.heightIn(min = height), contentPadding = PAIR_BUTTON_PADDING) { content() }
    else SecondaryButton(onClick = onClick, modifier = modifier.heightIn(min = height), contentPadding = PAIR_BUTTON_PADDING) { content() }
}

@Composable
private fun ReplyButton(onClick: () -> Unit, main: Boolean, isNew: Boolean, height: Dp, modifier: Modifier = Modifier) {
    val content: @Composable () -> Unit = { StackedLabel(Icons.Filled.Mic, stringResource(if (isNew) R.string.message_dictate else R.string.message_reply)) }
    if (main) Button(onClick = onClick, modifier = modifier.heightIn(min = height), contentPadding = PAIR_BUTTON_PADDING) { content() }
    else SecondaryButton(onClick = onClick, modifier = modifier.heightIn(min = height), contentPadding = PAIR_BUTTON_PADDING) { content() }
}

/**
 * Shows what was dictated before anything happens. As the default SMS app ([directSend]) we send it ourselves; otherwise
 * the messaging app opens on a draft and the person taps its send arrow, so the screen says so instead of promising "Envoyer".
 */
@Composable
fun ReplyConfirmScreen(
    item: MessageItem,
    text: String,
    onListen: () -> Unit,
    onSend: () -> Unit,
    onRedo: () -> Unit,
    onCancel: () -> Unit,
    directSend: Boolean = false,
    isNew: Boolean = false,
    notice: String? = null,
    whatsapp: Boolean = false,
    onOpenWhatsApp: (() -> Unit)? = null,
    /** Something is being read aloud: [onListen] then stops it. */
    speaking: Boolean = false,
) {
    SimpleTheme {
        // The text to check scrolls; "Envoyer" and "Annuler" stay pinned below it, so the main action is never hidden off screen.
        Column(
            Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(if (LocalDensity.current.fontScale >= 1.3f) 8.dp else 12.dp), // the words to check need every line
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // One line for who it goes to: the height belongs to the words to check.
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Avatar(item.displayContact, Modifier.size(64.dp), initialSize = 32.sp)
                Text(
                    stringResource(if (whatsapp) R.string.reply_to_whatsapp else if (isNew) R.string.write_to else R.string.reply_to, item.message.from),
                    fontSize = SimpleType.Button, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).semantics { heading() },
                )
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (notice != null) Text(notice, fontSize = 24.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text(text, fontSize = SimpleType.Title, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                if (onOpenWhatsApp != null) {
                    Button(onClick = onOpenWhatsApp, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
                        IconLabel(Icons.AutoMirrored.Filled.OpenInNew, stringResource(R.string.whatsapp_open), SimpleType.Button)
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                SecondaryButton(settled(speaking, onListen), Modifier.weight(1f).heightIn(min = 72.dp), contentPadding = PAIR_BUTTON_PADDING) { ListenLabel(speaking) }
                SecondaryButton(onRedo, Modifier.weight(1f).heightIn(min = 72.dp), contentPadding = PAIR_BUTTON_PADDING) { StackedLabel(Icons.Filled.Mic, stringResource(R.string.reply_redo)) }
            }
            // What the button will do, when it is not simply sending: always in view, just above it.
            if (whatsapp || !directSend) Text(stringResource(if (whatsapp) R.string.reply_hint_whatsapp else R.string.reply_hint), fontSize = SimpleType.Body, textAlign = TextAlign.Center)
            // On one line in large letters too: the line saved shows the end of the message.
            Button(onClick = onSend, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp), contentPadding = PAIR_BUTTON_PADDING) {
                IconLabel(
                    if (whatsapp || directSend) Icons.AutoMirrored.Filled.Send else Icons.AutoMirrored.Filled.OpenInNew, // the arrow is Messages' own, on the next screen
                    stringResource(if (whatsapp) R.string.reply_send_whatsapp else if (directSend) R.string.reply_send_direct else R.string.reply_send),
                    if (LocalDensity.current.fontScale >= 1.3f) SimpleType.Body else SimpleType.Button,
                )
            }
            SecondaryButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
                IconLabel(Icons.Filled.Close, stringResource(R.string.reply_cancel), SimpleType.Button)
            }
        }
    }
}
