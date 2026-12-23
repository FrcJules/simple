package app.simple.launcher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** The one card above the tiles, in place of the greeting. [onClick]: the whole card is the button (little room). */
@Composable
internal fun HomeBanner(compact: Boolean, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, onClickLabel: String? = null, content: @Composable ColumnScope.() -> Unit) {
    val colors = MaterialTheme.colorScheme
    val touch = if (onClick != null) Modifier.clickable(role = Role.Button, onClickLabel = onClickLabel, onClick = onClick).semantics(mergeDescendants = true) {} else Modifier
    // A Surface, not a Card: it hands its minimum height down, so that a short answer stays in the middle of a held height.
    Surface(
        modifier.fillMaxWidth().clip(CardDefaults.shape).then(touch),
        shape = CardDefaults.shape, color = colors.primaryContainer, contentColor = colors.onPrimaryContainer,
        border = BorderStroke(2.dp, colors.onSurface),
    ) {
        Column(Modifier.padding(if (compact) 8.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically), content = content)
    }
}

/** With [hold], as tall as it was before: once a banner is answered, the tiles must not slide under a finger that taps twice. */
@Composable
internal fun heldHeight(hold: Boolean): Modifier {
    var height by remember { mutableIntStateOf(0) }
    return if (hold) Modifier.heightIn(min = with(LocalDensity.current) { height.toDp() }) else Modifier.onSizeChanged { height = it.height }
}

/** At the end of a compact banner: says that the card can be touched. */
@Composable
internal fun RoundSign(icon: ImageVector) {
    val colors = MaterialTheme.colorScheme
    Box(Modifier.size(48.dp).clip(CircleShape).background(colors.primary), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(32.dp))
    }
}

/** Longer than a double tap, shorter than reading a name. */
internal const val SETTLE_MS = 700L

/** For a button whose meaning changes when it is touched ("Écouter", then "Arrêter"): the second tap of a trembling finger does nothing. */
@Composable
internal fun settled(state: Any?, onClick: () -> Unit): () -> Unit {
    var seen by remember { mutableStateOf(state) }
    LaunchedEffect(state) {
        if (seen != state) {
            delay(SETTLE_MS)
            seen = state
        }
    }
    return { if (seen == state) onClick() }
}
