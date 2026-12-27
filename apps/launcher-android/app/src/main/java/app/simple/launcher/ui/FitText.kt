package app.simple.launcher.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp

/**
 * A short label (tile, tab, name) that never breaks inside a word: "Message / s" is unreadable for someone who reads little.
 * Lines break between words or just after a hyphen ("Marie-" / "Christine"); if the widest word does not fit on one line (large system font, small screen),
 * the text gets smaller instead of being cut in the middle, but never smaller on screen than [minFontSize] at the normal font size
 * (24 sp, the project's minimum): someone who enlarged the system font still gets at least what everyone else gets.
 */
@Composable
fun FitText(
    text: String,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
    fontWeight: FontWeight? = null,
    textAlign: TextAlign = TextAlign.Center,
    minFontSize: TextUnit = 24.sp,
    maxLines: Int = MAX_LINES,
    /** What a screen reader says, when it needs more words than the eye ("Appeler Marie" beside a telephone). */
    spoken: String = text,
    onTextLayout: (TextLayoutResult) -> Unit = {},
) {
    BoxWithConstraints(modifier) {
        val measurer = rememberTextMeasurer()
        val style = LocalTextStyle.current.copy(fontWeight = fontWeight)
        val maxWidth = constraints.maxWidth
        // sp grow with the system font scale: divide so the floor is the same rendered size as minFontSize at scale 1.
        val floor = minOf(fontSize.value, minFontSize.value / LocalDensity.current.fontScale)
        val size = remember(text, fontSize, floor, fontWeight, maxWidth, style) {
            val words = text.split(WORD_BREAK).filter { it.isNotBlank() }
            fun widest(size: Float) = words.maxOfOrNull { measurer.measure(it, style.copy(fontSize = size.sp), softWrap = false).size.width } ?: 0
            var s = fontSize.value
            while (s - 1f >= floor && widest(s) > maxWidth) s -= 1f
            s.sp
        }
        // A zero-width space after each hyphen lets the line break there; screen readers and tests still get the plain text.
        Text(
            text.replace("-", "-\u200B"),
            fontSize = size, fontWeight = fontWeight, textAlign = textAlign, maxLines = maxLines, overflow = TextOverflow.Ellipsis, onTextLayout = onTextLayout,
            modifier = Modifier.clearAndSetSemantics { this.text = AnnotatedString(spoken) },
        )
    }
}

/** Where a line may break: spaces, and just after a hyphen. */
private val WORD_BREAK = Regex("\\s+|(?<=-)")
private const val MAX_LINES = 4
