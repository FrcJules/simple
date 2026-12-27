package app.simple.launcher.ui

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.BatteryAlert
import androidx.compose.material.icons.filled.BatteryChargingFull
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.runtime.remember
import androidx.compose.material3.Badge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.simple.launcher.R
import app.simple.launcher.apps.AppInfo
import app.simple.launcher.calls.MissedCallItem
import app.simple.launcher.config.TileAction
import app.simple.launcher.config.TileConfig
import app.simple.launcher.config.UiConfig
import app.simple.launcher.phone.Unreachable
import app.simple.launcher.reminders.DueReminder

@Composable
fun HomeScreen(
    seniorName: String,
    unreadMessages: Int = 0,
    config: UiConfig = UiConfig.Default,
    status: HomeStatus? = null,
    onSecretTap: () -> Unit = {},
    onTile: (TileConfig) -> Unit = {},
    showSetupHint: Boolean = false,
    onSetup: () -> Unit = {},
    /** Name and icon of the app behind an "app" tile; null when it is not installed. */
    appInfo: (String) -> AppInfo? = { null },
    missedCall: MissedCallItem? = null,
    nowMs: Long = System.currentTimeMillis(),
    onCallBack: (MissedCallItem) -> Unit = {},
    onMissedCallSeen: (MissedCallItem) -> Unit = {},
    onMissedCallUndo: () -> Unit = {},
    /** The family cannot reach this phone (muted, airplane mode): said until it is repaired. */
    unreachable: Unreachable? = null,
    onRepair: (Unreachable) -> Unit = {},
    reminder: DueReminder? = null,
    onReminderDone: (DueReminder) -> Unit = {},
    onReminderUndo: () -> Unit = {},
) {
    SimpleTheme {
        BoxWithConstraints(Modifier.fillMaxSize()) {
        // Little room (small phone, large system font): closer together, and a missed call takes one line, so the tiles stay usable.
        val tight = maxHeight < TIGHT_HEIGHT || LocalDensity.current.fontScale >= 1.3f
        val gap = if (tight) 8.dp else 16.dp
        Column(
            modifier = Modifier.fillMaxSize().padding(if (tight) 12.dp else 16.dp),
            verticalArrangement = Arrangement.spacedBy(gap),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // A battery warning and a missed call on a small screen: no date and fewer words, so that the tiles keep their names.
            if (status != null) StatusBar(status, onSecretTap, brief = (tight && (missedCall != null || unreachable != null || reminder != null) && status.batteryLow && !status.charging))
            val greeting = if (seniorName.isBlank()) stringResource(R.string.greeting_anonymous) else stringResource(R.string.greeting, seniorName)
            // Somebody called, or cannot call: that takes the place of the greeting, so the tiles keep their size.
            // One banner at a time. A reminder comes first while it rings: only "C'est fait" stops it. Then the missing network (nobody can be called back), then the call,
            // then a reminder that no longer rings; a muted phone waits behind.
            val muted = unreachable == Unreachable.MUTED || unreachable == Unreachable.SILENCED
            val reminderFirst = reminder != null && (reminder.noted || reminder.ringing || (missedCall == null && unreachable != Unreachable.AIRPLANE))
            if (reminder != null && reminderFirst) ReminderBanner(reminder, compact = tight, muted = muted, onDone = { onReminderDone(reminder) }, onUndo = onReminderUndo)
            else if (unreachable != null && (missedCall == null || unreachable == Unreachable.AIRPLANE)) UnreachableBanner(unreachable, compact = tight, onRepair = { onRepair(unreachable) })
            else if (missedCall != null) MissedCallBanner(missedCall, nowMs, compact = tight, onCallBack = { onCallBack(missedCall) }, onSeen = { onMissedCallSeen(missedCall) }, onUndo = onMissedCallUndo)
            else Text(greeting, fontSize = 32.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(), maxLines = 2, overflow = TextOverflow.Ellipsis)
            config.home.tiles.chunked(config.home.columns).forEach { rowTiles ->
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    // More than six rubriques: smaller pictures so that eight still fit one screen without scrolling (a hidden gesture).
                    val picture = if (config.home.tiles.size > 6) 48.dp else 72.dp
                    rowTiles.forEach { Tile(it, if (it.action == TileAction.MESSAGES) unreadMessages else 0, it.app?.let(appInfo), picture, onTile) }
                    // Keep tile widths equal when the last row is not full.
                    repeat(config.home.columns - rowTiles.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            // Until the family has chosen a code: the one visible way in to the settings (afterwards only the hidden gesture and the "Réglages" icon).
            if (showSetupHint) {
                SecondaryButton(onClick = onSetup, modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)) {
                    Text(stringResource(R.string.home_setup_hint), fontSize = 24.sp, textAlign = TextAlign.Center)
                }
            }
        }
        }
    }
}

private val MIN_PICTURE = 28.dp

/** "2 nouveaux" is written only when the picture above it keeps this size: the count is on it already. */
private val PICTURE_WITH_COUNT = 48.dp

/** The count sticks out above the picture, more so in a large font. */
private val BADGE_ROOM = 16.sp

/** Below this height left to the home screen, everything is closer together. */
private val TIGHT_HEIGHT = 700.dp

@Composable
private fun RowScope.Tile(tile: TileConfig, badge: Int, app: AppInfo?, pictureSize: androidx.compose.ui.unit.Dp, onTile: (TileConfig) -> Unit) {
    // An app tile whose app is gone says so right on the home screen (a warning picture and plain words), not only when touched.
    val gone = tile.action == TileAction.APP && app == null
    val haptic = LocalHapticFeedback.current
    Card(
        Modifier.weight(1f).fillMaxSize()
            .clickable(role = Role.Button) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                onTile(tile)
            }
            .semantics(mergeDescendants = true) {},
        // An outline in the text colour: tile colours sit close to the background (about 1.2:1), and the senior must see
        // where each tile starts, whatever the palette.
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.onSurface),
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
            // The words come first: the picture shrinks before the name is cut, and "2 nouveaux" (already on the picture) goes before that.
            val line = with(LocalDensity.current) { 32.sp.toDp() }
            val badgeRoom = with(LocalDensity.current) { BADGE_ROOM.toDp() }
            val newLine = badge > 0 && maxHeight >= line * 3 + PICTURE_WITH_COUNT + badgeRoom // "2 nouveaux" may take two lines
            val label = if (gone) stringResource(R.string.tile_app_gone) else (if (tile.action == TileAction.APP) app?.label?.ifEmpty { null } else tile.label) ?: stringResource(tile.action.defaultLabel)
            // In large letters "Mes photos" takes two lines: the picture leaves room for both.
            val labelLines = if (LocalDensity.current.fontScale >= 1.3f && label.contains(' ')) 2 else 1
            val room = maxHeight - line * (if (newLine) labelLines + 2 else labelLines) - (if (labelLines > 1) 12.dp else 0.dp) - (if (badge > 0) badgeRoom else 0.dp)
            val shown = room.coerceIn(MIN_PICTURE, pictureSize)
            val pictured = badge > 0 || room >= MIN_PICTURE // no room for both: the name alone is better than half a name (the count needs its picture)
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(top = if (badge > 0) badgeRoom else 0.dp)) {
                if (pictured) BadgedBox(badge = {
                    if (badge > 0) Badge(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) { Text("$badge", fontSize = SimpleType.Body, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp)) }
                }) {
                    val picture = app?.icon
                    if (picture != null) Image(picture, contentDescription = null, modifier = Modifier.size(shown))
                    else if (gone) Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(shown))
                    else Icon(tile.icon.vector(), contentDescription = null, modifier = Modifier.size(shown))
                }
                FitText(
                    label,
                    fontSize = 24.sp,
                )
                if (newLine) {
                    Text(
                        when {
                            badge == 1 -> stringResource(R.string.tile_new_one)
                            badge > 9 -> stringResource(R.string.tile_new_many)
                            else -> stringResource(R.string.tile_new_count, badge)
                        },
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

/** Time, date and battery. The clock is also the family's hidden way into the settings (no visible hint). */
@Composable
private fun StatusBar(status: HomeStatus, onSecretTap: () -> Unit, brief: Boolean) {
    val counter = remember { SecretTapCounter() }
    val alert = status.batteryLow && !status.charging
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // The date may wrap (large system font, narrow screen); the battery keeps its few characters whole.
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.weight(1f).heightIn(min = 64.dp).clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {
                    if (counter.tap(System.currentTimeMillis())) onSecretTap()
                },
            ) {
                Text(status.time, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                if (!brief) Text(status.date, fontSize = 24.sp)
            }
            val pct = status.batteryPercent
            if (pct != null && !alert) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(if (status.charging) Icons.Filled.BatteryChargingFull else Icons.Filled.BatteryFull, contentDescription = null, modifier = Modifier.size(40.dp))
                    val full = stringResource(if (status.charging) R.string.battery_charging else R.string.battery_level, pct)
                    // The word took the room of the date, and was cut in two in large letters: the picture of the battery says it.
                    Text(stringResource(R.string.battery_percent, pct), fontSize = 24.sp, maxLines = 1, softWrap = false, modifier = Modifier.clearAndSetSemantics { contentDescription = full })
                }
            }
        }
        // Something to do about it: a line of its own. In the corner this sentence was cut into six lines and pushed the tiles away.
        if (alert) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.BatteryAlert, contentDescription = null, modifier = Modifier.size(40.dp))
                Text(stringResource(if (brief) R.string.battery_low_short else R.string.battery_low, status.batteryPercent ?: 0), fontSize = 24.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}
