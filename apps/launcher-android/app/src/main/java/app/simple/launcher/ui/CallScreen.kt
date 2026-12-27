package app.simple.launcher.ui

import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.flow.first
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.material.icons.filled.History
import androidx.annotation.StringRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.material.icons.automirrored.filled.Backspace
import app.simple.launcher.ContactSearch
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.semantics.selected
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Check
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.unit.sp
import app.simple.launcher.Contact
import app.simple.launcher.R
import coil.compose.AsyncImage

private enum class PickTab { FAVORITES, ALL }

/**
 * Choosing a person, to call or to write to: the family's favourites first, or everybody ("Général"), or a search by the first letters
 * of the first name on a big on-screen keyboard (a phone keyboard has keys far too small). Touching a person only reports the choice;
 * the caller asks for the confirmation. With no favourite yet, everybody is shown at once.
 */
@Composable
fun PersonPicker(
    @StringRes title: Int,
    favorites: List<Contact>,
    all: List<Contact>,
    onBack: () -> Unit,
    allLoaded: Boolean = true,
    /** "Derniers appels"; null when choosing who to write to. */
    onHistory: (() -> Unit)? = null,
    onPick: (Contact) -> Unit,
) {
    var chosenTab by remember { mutableStateOf<PickTab?>(null) }
    var searching by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val tab = chosenTab ?: if (favorites.isEmpty()) PickTab.ALL else PickTab.FAVORITES
    SimpleTheme {
        if (searching) {
            SearchPanel(all = all, allLoaded = allLoaded, query = query, onQuery = { query = it }, onPick = onPick, onClose = { searching = false; query = "" })
        } else {
            val shown = if (tab == PickTab.FAVORITES) favorites else all
            Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(stringResource(title), fontSize = 32.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    TabButton(stringResource(R.string.call_tab_favorites), tab == PickTab.FAVORITES, Modifier.weight(1f)) { chosenTab = PickTab.FAVORITES }
                    TabButton(stringResource(R.string.call_tab_all), tab == PickTab.ALL, Modifier.weight(1f)) { chosenTab = PickTab.ALL }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    val padding = PaddingValues(8.dp)
                    // The same height for both, with room for "Derniers appels" on two lines.
                    val height = if (onHistory == null) 72.dp else pairHeight()
                    SecondaryButton(onClick = { searching = true }, modifier = Modifier.weight(1f).heightIn(min = height), contentPadding = padding) { if (onHistory == null) IconLabel(Icons.Filled.Search, stringResource(R.string.call_search), SimpleType.Button) else StackedLabel(Icons.Filled.Search, stringResource(R.string.call_search)) }
                    if (onHistory != null) SecondaryButton(onClick = onHistory, modifier = Modifier.weight(1f).heightIn(min = height), contentPadding = padding) { StackedLabel(Icons.Filled.History, stringResource(R.string.call_history)) }
                }
                if (shown.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text(
                            stringResource(if (tab == PickTab.FAVORITES) R.string.no_favorites else R.string.no_contacts),
                            fontSize = 24.sp, textAlign = TextAlign.Center,
                        )
                    }
                } else {
                    val grid = remember(tab) { LazyGridState() }
                    Box(Modifier.weight(1f)) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(2),
                            modifier = Modifier.fillMaxSize(),
                            state = grid,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            items(shown, key = { it.id }) { c -> ContactCard(c) { onPick(c) } }
                        }
                        ScrollArrows(grid) { grid.layoutInfo.viewportSize.height }
                    }
                }
                BackButton(onBack)
            }
        }
    }
}

/** Who to call: the picker, then a confirmation; nothing is dialled before "Oui, appeler". */
@Composable
fun CallScreen(favorites: List<Contact>, all: List<Contact>, onBack: () -> Unit, allLoaded: Boolean = true, onHistory: (() -> Unit)? = null, onCall: (Contact) -> Unit) {
    var selected by remember { mutableStateOf<Contact?>(null) }
    SimpleTheme {
        PersonPicker(R.string.call_title, favorites, all, onBack, allLoaded, onHistory) { selected = it }
        selected?.let { c -> CallConfirmDialog(c, onYes = { selected = null; onCall(c) }, onNo = { selected = null }) }
    }
}

/** "Appeler Marie ?": asked before every call, whichever way it was started. */
@Composable
fun CallConfirmDialog(contact: Contact, onYes: () -> Unit, onNo: () -> Unit) {
    val haptic = LocalHapticFeedback.current
    Dialog(onDismissRequest = onNo) {
        // Inside the dialog: a dialog starts again from the system's font size, without the one the family chose.
        SimpleTheme(fill = false) {
            Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surface, border = BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface)) {
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(stringResource(R.string.call_confirm, contact.name), fontSize = 28.sp, textAlign = TextAlign.Center)
                    // Capped so that both buttons stay in view on a small screen or with a large system font.
                    Avatar(contact, Modifier.fillMaxWidth(0.6f).aspectRatio(1f))
                    // Full-width stacked buttons: easier targets, no unequal right-aligned pair.
                    Button(
                        onClick = { haptic.performHapticFeedback(HapticFeedbackType.LongPress); onYes() },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.call_yes), fontSize = 28.sp)
                    }
                    SecondaryButton(onClick = onNo, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
                        Icon(Icons.Filled.Close, contentDescription = null)
                        Spacer(Modifier.width(12.dp))
                        Text(stringResource(R.string.call_no), fontSize = 28.sp)
                    }
                }
            }
        }
    }
}

/** The selected tab is filled and carries a tick: the choice never depends on colour alone. */
@Composable
private fun TabButton(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val content: @Composable () -> Unit = {
        if (selected) {
            Icon(Icons.Filled.Check, contentDescription = null)
            Spacer(Modifier.width(4.dp))
        }
        FitText(label, fontSize = 28.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal)
    }
    val tabModifier = modifier.heightIn(min = 72.dp).semantics { this.selected = selected; role = Role.Tab }
    // Narrow side padding: on a small screen or with a large font, the label needs the room more than the margins do.
    val padding = PaddingValues(horizontal = 8.dp, vertical = 8.dp)
    if (selected) Button(onClick, tabModifier, contentPadding = padding) { content() }
    else SecondaryButton(onClick, tabModifier, contentPadding = padding) { content() }
}

private const val SEARCH_KEY_COLUMNS = 6
private val SEARCH_LETTERS = ('A'..'Z').toList()

/** Height of one letter key: smaller than the 64 dp of buttons elsewhere on purpose (26 keys must leave room for the results). */
private val SEARCH_KEY_HEIGHT = 48.dp

/**
 * Top: back, the letters typed, and the two correction keys. Middle: every person who matches, as a list that scrolls (all of them,
 * not two). Bottom, in reach of the thumb: the 26 letter keys, 5 per row, compact so that the results keep most of the screen.
 */
@Composable
private fun SearchPanel(all: List<Contact>, allLoaded: Boolean, query: String, onQuery: (String) -> Unit, onPick: (Contact) -> Unit, onClose: () -> Unit) {
    val matches = remember(all, query) { if (query.isEmpty()) emptyList() else ContactSearch.filter(all, query) }
    BackHandler(onBack = onClose) // back to the faces, not out of the screen
    val haptic = LocalHapticFeedback.current
    val type: (String) -> Unit = { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onQuery(it) }
    Column(Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        val typedLabel = stringResource(R.string.call_search_typed, query.ifEmpty { "-" })
        val closeText = stringResource(R.string.call_search_close)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            // The arrow is the usual "back"; it leaves the search and keeps nothing.
            SecondaryButton(
                onClick = onClose,
                modifier = Modifier.size(64.dp).semantics { contentDescription = closeText },
                contentPadding = PaddingValues(0.dp),
            ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null, modifier = Modifier.size(32.dp)) }
            Spacer(Modifier.width(12.dp))
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.weight(1f).heightIn(min = 64.dp).semantics { contentDescription = typedLabel; liveRegion = LiveRegionMode.Polite },
            ) {
                Box(Modifier.padding(horizontal = 6.dp), contentAlignment = Alignment.Center) {
                    Text(query.ifEmpty { "…" }, fontSize = if (query.length > 9) 24.sp else 32.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Spacer(Modifier.width(12.dp))
            EditKey(Icons.AutoMirrored.Filled.Backspace, stringResource(R.string.call_search_erase), filled = true) { type(query.dropLast(1)) }
            Spacer(Modifier.width(24.dp)) // wide gap: "one letter back" and "start again" are never confused
            EditKey(Icons.Filled.RestartAlt, stringResource(R.string.call_search_clear), filled = false) { type("") }
        }
        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                query.isEmpty() -> Text(
                    stringResource(R.string.call_search_title), fontSize = 24.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 16.dp),
                )
                !allLoaded -> Text(
                    stringResource(R.string.call_search_loading), fontSize = 24.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 16.dp),
                )
                all.isEmpty() -> Text(
                    stringResource(R.string.call_search_no_contacts), fontSize = 24.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 16.dp),
                )
                matches.isEmpty() -> Text(
                    pluralStringResource(R.plurals.call_search_none_of, all.size, all.size), fontSize = 24.sp, textAlign = TextAlign.Center,
                    modifier = Modifier.align(Alignment.Center).padding(horizontal = 16.dp),
                )
                else -> LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    // With more people than fit, the count says there are more below.
                    if (matches.size > 3) item { Text(pluralStringResource(R.plurals.call_search_count, matches.size, matches.size), fontSize = 24.sp, fontWeight = FontWeight.Bold) }
                    items(matches.take(SEARCH_MAX_RESULTS), key = { it.id }) { c -> ResultRow(c) { onPick(c) } }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            SEARCH_LETTERS.chunked(SEARCH_KEY_COLUMNS).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { letter -> SearchKey(letter.toString(), Modifier.weight(1f)) { type(query + letter) } }
                    repeat(SEARCH_KEY_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) } // the last row (Z) keeps the same key width
                }
            }
        }
    }
}

/** Time to read "J'appelle Marie…" and to change one's mind. */
const val CALL_WAIT_MS = 3_000L
private const val VOICE_WAIT_MS = 8_000L

/** A breath between the last word and the ringing. */
private const val AFTER_VOICE_MS = 700L

private const val SEARCH_MAX_RESULTS = 100

/** A correction key: an icon (and its spoken name), 64 dp square. Backspace is filled (the usual one), "start again" is only outlined. */
@Composable
private fun EditKey(icon: androidx.compose.ui.graphics.vector.ImageVector, name: String, filled: Boolean, onClick: () -> Unit) {
    val modifier = Modifier.size(64.dp).semantics { contentDescription = name }
    if (filled) {
        Button(onClick = onClick, modifier = modifier, contentPadding = PaddingValues(0.dp)) { Icon(icon, contentDescription = null, modifier = Modifier.size(32.dp)) }
    } else {
        SecondaryButton(onClick = onClick, modifier = modifier, contentPadding = PaddingValues(0.dp)) { Icon(icon, contentDescription = null, modifier = Modifier.size(32.dp)) }
    }
}

@Composable
private fun SearchKey(label: String, modifier: Modifier, onClick: () -> Unit) {
    val spoken = stringResource(R.string.call_search_letter, label)
    FilledTonalButton(onClick = onClick, modifier = modifier.height(SEARCH_KEY_HEIGHT).semantics { contentDescription = spoken }, contentPadding = PaddingValues(0.dp)) {
        Text(label, fontSize = 28.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ResultRow(contact: Contact, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).semantics(mergeDescendants = true) {}) {
        Row(Modifier.padding(horizontal = 4.dp).heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Avatar(contact, Modifier.size(56.dp), initialSize = 28.sp)
            Text(contact.name, fontSize = 28.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        }
    }
}

/**
 * Shown between the confirmation and the system call screen: gives clear feedback and a last chance to cancel. [waitMs]: longer when
 * nothing was asked before. While [speaking] ("J'appelle Marie…" said aloud) the call waits for the end of the sentence, which the ringing
 * would cut; but not for ever, should the voice never say that it has finished.
 */
@Composable
fun CallingScreen(contact: Contact, onCancel: () -> Unit, waitMs: Long = CALL_WAIT_MS, speaking: Boolean = false, onLaunch: () -> Unit) {
    val stillSpeaking by androidx.compose.runtime.rememberUpdatedState(speaking)
    androidx.compose.runtime.LaunchedEffect(contact.id) {
        kotlinx.coroutines.delay(waitMs)
        if (stillSpeaking) {
            kotlinx.coroutines.withTimeoutOrNull(VOICE_WAIT_MS) { androidx.compose.runtime.snapshotFlow { stillSpeaking }.first { !it } }
            kotlinx.coroutines.delay(AFTER_VOICE_MS)
        }
        onLaunch()
    }
    SimpleTheme {
        // Photo and name in the middle, "Non, annuler" at the bottom where the back button always is.
        Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Avatar(contact, Modifier.fillMaxWidth(0.7f).aspectRatio(1f))
                Text(stringResource(R.string.calling, contact.name), fontSize = SimpleType.Large, textAlign = TextAlign.Center)
            }
            SecondaryButton(onClick = onCancel, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
                Icon(Icons.Filled.Close, contentDescription = null)
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.call_no), fontSize = SimpleType.Button)
            }
        }
    }
}

@Composable
fun BackButton(onBack: () -> Unit) {
    SecondaryButton(onClick = onBack, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null)
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.back), fontSize = SimpleType.Button)
    }
}

@Composable
internal fun ContactCard(contact: Contact, onClick: () -> Unit) {
    Card(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick).semantics(mergeDescendants = true) {}, border = BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface)) {
        Column(Modifier.padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Avatar(contact, Modifier.fillMaxWidth().aspectRatio(1f))
            FitText(contact.name, fontSize = 28.sp, modifier = Modifier.padding(top = 8.dp))
        }
    }
}

/** The contact's photo, or a large initial when there is none. */
@Composable
internal fun Avatar(contact: Contact, modifier: Modifier, initialSize: TextUnit = 72.sp) {
    val shape = RoundedCornerShape(16.dp)
    if (contact.photoUri != null) {
        AsyncImage(
            model = contact.photoUri,
            contentDescription = contact.name,
            contentScale = ContentScale.Crop,
            modifier = modifier.clip(shape),
        )
    } else {
        Box(modifier.clip(shape).background(MaterialTheme.colorScheme.primaryContainer), contentAlignment = Alignment.Center) {
            if (contact.initial.firstOrNull()?.isLetter() == true) {
                // Own colour: inside a highlighted (unread) card the inherited content colour is meant for the card, not this box.
                // A picture, not words to read: it fills its box the same way whatever the font size of the phone.
                Text(contact.initial, fontSize = with(LocalDensity.current) { initialSize.value.dp.toSp() }, color = MaterialTheme.colorScheme.onPrimaryContainer)
            } else {
                Icon(Icons.Filled.Person, contentDescription = null, modifier = Modifier.fillMaxSize(0.6f))
            }
        }
    }
}
