package app.simple.launcher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AirplanemodeActive
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.simple.launcher.R
import app.simple.launcher.phone.Unreachable

/**
 * "Le son est coupé" with the one button that repairs it. It goes away by itself once the phone can be reached, and only then:
 * nothing to dismiss, nothing to understand. [compact]: the whole card is the button, so that the tiles keep a usable size.
 */
@Composable
internal fun UnreachableBanner(problem: Unreachable, compact: Boolean, onRepair: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val muted = problem == Unreachable.MUTED
    val title = stringResource(if (muted) R.string.muted_title else R.string.airplane_title)
    val action = stringResource(if (muted) R.string.muted_repair else R.string.airplane_repair)
    val touch = if (compact) Modifier.clickable(role = Role.Button, onClickLabel = action, onClick = onRepair).semantics(mergeDescendants = true) {} else Modifier
    Card(
        Modifier.fillMaxWidth().clip(CardDefaults.shape).then(touch),
        colors = CardDefaults.cardColors(containerColor = colors.primaryContainer, contentColor = colors.onPrimaryContainer),
        border = BorderStroke(2.dp, colors.onSurface),
    ) {
        Column(Modifier.padding(if (compact) 8.dp else 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(Modifier.heightIn(min = 56.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(if (muted) Icons.Filled.NotificationsOff else Icons.Filled.AirplanemodeActive, contentDescription = null, modifier = Modifier.size(48.dp))
                Column(Modifier.weight(1f)) {
                    Text(title, fontSize = if (compact) SimpleType.Body else SimpleType.Button, fontWeight = FontWeight.Bold)
                    if (!compact) Text(stringResource(if (muted) R.string.muted_why else R.string.airplane_why), fontSize = SimpleType.Body)
                }
                if (compact) Box(Modifier.size(48.dp).clip(CircleShape).background(colors.primary), contentAlignment = Alignment.Center) {
                    Icon(if (muted) Icons.Filled.NotificationsActive else Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = colors.onPrimary, modifier = Modifier.size(32.dp))
                }
            }
            if (!compact) Button(onRepair, Modifier.fillMaxWidth().heightIn(min = 64.dp)) { IconLabel(if (muted) Icons.Filled.NotificationsActive else Icons.Filled.Settings, action) }
        }
    }
}
