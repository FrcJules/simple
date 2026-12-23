package app.simple.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
) {
    SimpleTheme {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (status != null) StatusBar(status, onSecretTap)
            val greeting = if (seniorName.isBlank()) stringResource(R.string.greeting_anonymous) else stringResource(R.string.greeting, seniorName)
            // Somebody called: that takes the place of the greeting, so the tiles keep their size.
            if (missedCall != null) MissedCallBanner(missedCall, nowMs, onCallBack = { onCallBack(missedCall) }, onSeen = { onMissedCallSeen(missedCall) })
            else Text(greeting, fontSize = 32.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth(), maxLines = 2, overflow = TextOverflow.Ellipsis)
            config.home.tiles.chunked(config.home.columns).forEach { rowTiles ->
                Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    // More than four rubriques: smaller pictures so that eight still fit one screen without scrolling (a hidden gesture).
                    val picture = if (config.home.tiles.size > 4) 48.dp else 72.dp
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
        Box(Modifier.fillMaxSize().padding(8.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                BadgedBox(badge = {
                    if (badge > 0) Badge(containerColor = MaterialTheme.colorScheme.primary, contentColor = MaterialTheme.colorScheme.onPrimary) { Text("$badge", fontSize = SimpleType.Body, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 6.dp)) }
                }) {
                    val picture = app?.icon
                    if (picture != null) Image(picture, contentDescription = null, modifier = Modifier.size(pictureSize))
                    else if (gone) Icon(Icons.Filled.Warning, contentDescription = null, modifier = Modifier.size(pictureSize))
                    else Icon(tile.icon.vector(), contentDescription = null, modifier = Modifier.size(pictureSize))
                }
                FitText(
                    if (gone) stringResource(R.string.tile_app_gone) else (if (tile.action == TileAction.APP) app?.label?.ifEmpty { null } else tile.label) ?: stringResource(tile.action.defaultLabel),
                    fontSize = 24.sp,
                )
                if (badge > 0) {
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
private fun StatusBar(status: HomeStatus, onSecretTap: () -> Unit) {
    val counter = remember { SecretTapCounter() }
    // Both halves may shrink and wrap (large system font, narrow screen): nothing is clipped or pushed off screen.
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier.weight(1f, fill = false).heightIn(min = 64.dp).clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {
                if (counter.tap(System.currentTimeMillis())) onSecretTap()
            },
        ) {
            Text(status.time, fontSize = 40.sp, fontWeight = FontWeight.Bold)
            Text(status.date, fontSize = 24.sp)
        }
        val pct = status.batteryPercent
        if (pct != null) {
            // Icon + words carry the state; colour is never the only signal.
            val label = when {
                status.charging -> stringResource(R.string.battery_charging, pct)
                status.batteryLow -> stringResource(R.string.battery_low, pct)
                else -> stringResource(R.string.battery_level, pct)
            }
            Row(Modifier.weight(1f, fill = false), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    when {
                        status.charging -> Icons.Filled.BatteryChargingFull
                        status.batteryLow -> Icons.Filled.BatteryAlert
                        else -> Icons.Filled.BatteryFull
                    },
                    contentDescription = null,
                    modifier = Modifier.size(40.dp),
                )
                Text(
                    label,
                    fontSize = 24.sp,
                    fontWeight = if (status.batteryLow && !status.charging) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.End,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }
        }
    }
}
