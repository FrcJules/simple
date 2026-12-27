package app.simple.launcher.ui

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * The text sizes of the senior's screens, in one place (never below 24 sp). Family-only screens may be denser.
 * New text should pick one of these instead of a number of its own.
 */
object SimpleType {
    /** Running text, times, statuses. */
    val Body = 24.sp
    /** Button labels and list names. */
    val Button = 28.sp
    /** Screen titles and the message being read. */
    val Title = 32.sp
    /** The one thing a screen is about ("J'appelle Marie…"). */
    val Large = 36.sp
}

/** An icon as tall as the words beside it, so that it grows with the font the person reads. */
@Composable
internal fun iconSizeFor(fontSize: TextUnit) = with(LocalDensity.current) { fontSize.toDp() }.coerceAtLeast(24.dp)

/** Two stacked buttons side by side have the same height, with room for a label on two lines (which very large letters get smaller for). */
@Composable
internal fun pairHeight() = iconSizeFor(SimpleType.Body) + minOf(with(LocalDensity.current) { SimpleType.Body.toDp() }, 36.dp) * 2.8f + 16.dp

/** Icon then label, side by side; a label on two lines stays centred next to its icon and never breaks inside a word. */
@Composable
fun RowScope.IconLabel(icon: ImageVector, label: String, fontSize: TextUnit = SimpleType.Body) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(iconSizeFor(fontSize)))
    Spacer(Modifier.width(8.dp))
    FitText(label, fontSize = fontSize, textAlign = TextAlign.Start, modifier = Modifier.weight(1f, fill = false))
}

/**
 * The secondary action of a screen (Retour, Plus tard, Non, Écrire…): an outline that is clearly visible, in the text colour of
 * the theme (Material's default is a pale grey border, about 1.5:1 on white). The main action stays a filled [androidx.compose.material3.Button].
 */
@Composable
fun SecondaryButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    content: @Composable RowScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        enabled = enabled,
        contentPadding = contentPadding,
        border = BorderStroke(2.dp, if (enabled) colors.onSurface else colors.onSurface.copy(alpha = 0.38f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = colors.onSurface),
        content = content,
    )
}
