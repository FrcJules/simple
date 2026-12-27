package app.simple.launcher.ui

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.simple.launcher.R
import app.simple.launcher.phone.Unreachable
import kotlinx.coroutines.delay

/**
 * "Le son est coupé" with the one button that repairs it. It goes away by itself once the phone can be reached, and only then:
 * nothing to dismiss, nothing to understand. [compact]: the whole card is the button, so that the tiles keep a usable size.
 */
@Composable
internal fun UnreachableBanner(problem: Unreachable, compact: Boolean, onRepair: () -> Unit) {
    val held = heldHeight(hold = problem == Unreachable.SOUND_BACK)
    // It may take the place of a missed call just as a finger comes down.
    var ready by remember(problem) { mutableStateOf(false) }
    LaunchedEffect(problem) {
        delay(SETTLE_MS)
        ready = true
    }
    if (problem == Unreachable.SOUND_BACK) {
        HomeBanner(compact, held) {
            Row(Modifier.heightIn(min = 56.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(48.dp))
                Text(stringResource(R.string.muted_repaired), Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }, fontSize = SimpleType.Button, fontWeight = FontWeight.Bold)
            }
        }
        return
    }
    val muted = problem != Unreachable.AIRPLANE
    val here = problem == Unreachable.MUTED // repaired by this very button; otherwise Android's settings are needed
    val action = stringResource(if (here) R.string.muted_repair else R.string.settings_repair)
    val repair = { if (ready) onRepair() }
    HomeBanner(compact, held, onClick = if (compact) repair else null, onClickLabel = action) {
        Row(Modifier.heightIn(min = 56.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(if (muted) Icons.Filled.NotificationsOff else Icons.Filled.AirplanemodeActive, contentDescription = null, modifier = Modifier.size(48.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(if (muted) R.string.muted_title else R.string.airplane_title), Modifier.semantics { liveRegion = LiveRegionMode.Polite },
                    fontSize = if (compact) SimpleType.Body else SimpleType.Button, fontWeight = if (compact) null else FontWeight.Bold,
                )
                // Little room: what the touch does matters more than the reason, and only that is in bold.
                Text(if (compact) action else stringResource(if (muted) R.string.muted_why else R.string.airplane_why), fontSize = SimpleType.Body, fontWeight = if (compact) FontWeight.Bold else null)
            }
            if (compact) RoundSign(if (here) Icons.Filled.NotificationsActive else Icons.AutoMirrored.Filled.KeyboardArrowRight)
        }
        if (!compact) Button(repair, Modifier.fillMaxWidth().heightIn(min = 64.dp)) { IconLabel(if (here) Icons.Filled.NotificationsActive else Icons.Filled.Settings, action) }
    }
}

/** Before Android's own settings, which are dense and have no way back in plain sight: what to touch there ([step]), and that home is next. */
@Composable
fun RepairScreen(problem: Unreachable, @StringRes step: Int, onOpen: () -> Unit, onBack: () -> Unit) {
    val airplane = problem == Unreachable.AIRPLANE
    SimpleTheme {
        BoxWithConstraints(Modifier.fillMaxSize()) {
        // Little room: "Puis revenez à l'accueil" must be seen without scrolling, a gesture nothing announces.
        val tight = maxHeight < 700.dp || LocalDensity.current.fontScale >= 1.3f
        val gap = if (tight) 8.dp else 16.dp
        Column(Modifier.fillMaxSize().padding(if (tight) 12.dp else 16.dp), verticalArrangement = Arrangement.spacedBy(gap)) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(gap, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(if (airplane) Icons.Filled.AirplanemodeActive else Icons.Filled.NotificationsOff, contentDescription = null, modifier = Modifier.size(if (tight) 48.dp else 80.dp))
                Text(
                    stringResource(step), Modifier.semantics { heading() },
                    fontSize = if (tight) SimpleType.Button else SimpleType.Title, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                )
                Text(stringResource(R.string.repair_then_home), fontSize = if (tight) SimpleType.Body else SimpleType.Button, textAlign = TextAlign.Center)
            }
            Button(onOpen, Modifier.fillMaxWidth().heightIn(min = 72.dp)) { IconLabel(Icons.Filled.Settings, stringResource(R.string.airplane_repair), SimpleType.Button) }
            BackButton(onBack)
        }
        }
    }
}
