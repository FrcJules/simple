package app.simple.launcher.ui

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.Surface
import androidx.compose.material3.lightColorScheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.simple.launcher.R
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.TextUnit
import app.simple.launcher.config.ThemeConfig

/** The active theme, provided once at the root from the JSON configuration (default: built-in high-contrast palette). */
val LocalThemeConfig = staticCompositionLocalOf { ThemeConfig.Default }

/** Explicit palette from [ThemeConfig] (validated for contrast by the parser), not dependent on the system dark mode. */
private fun ThemeConfig.toColorScheme() = lightColorScheme(
    primary = Color(primary),
    onPrimary = Color(onPrimary),
    primaryContainer = Color(accent),
    onPrimaryContainer = Color(text),
    background = Color(background),
    onBackground = Color(text),
    surface = Color(background),
    onSurface = Color(text),
    surfaceContainerHighest = Color(tile),
    // Fields, small labels, letter keys: otherwise Material's own greys, unreadable on the dark palette.
    surfaceVariant = Color(tile),
    onSurfaceVariant = Color(text),
    secondaryContainer = Color(tile),
    onSecondaryContainer = Color(text),
    // Outlines (cards, fields) in the text colour of the theme, like SecondaryButton: never Material's fixed grey.
    outline = Color(text),
    outlineVariant = Color(text),
)

/**
 * Atkinson Hyperlegible (Braille Institute, SIL OFL 1.1, see third_party/): every letter is easy to tell from its neighbours
 * (I l 1, 0 O, rn m), which matters more than style for a senior whose eyesight is failing. Only two files: Medium falls back to Regular, SemiBold and above to Bold.
 */
val SimpleFont = FontFamily(
    Font(R.font.atkinson_hyperlegible_regular, FontWeight.Normal),
    Font(R.font.atkinson_hyperlegible_bold, FontWeight.Bold),
)

/**
 * Our text is much larger than Material's defaults, whose styles carry a fixed line height (e.g. 24sp):
 * lines would overlap. Dropping it lets Android derive the spacing from the font size.
 * (`ProvideTextStyle` cannot do this: it merges, and an unspecified value keeps the old one.) Every style also gets [SimpleFont].
 */
private fun Typography.simple(): Typography {
    fun TextStyle.free() = copy(lineHeight = TextUnit.Unspecified, fontFamily = SimpleFont)
    return Typography(
        displayLarge = displayLarge.free(), displayMedium = displayMedium.free(), displaySmall = displaySmall.free(),
        headlineLarge = headlineLarge.free(), headlineMedium = headlineMedium.free(), headlineSmall = headlineSmall.free(),
        titleLarge = titleLarge.free(), titleMedium = titleMedium.free(), titleSmall = titleSmall.free(),
        bodyLarge = bodyLarge.free(), bodyMedium = bodyMedium.free(), bodySmall = bodySmall.free(),
        labelLarge = labelLarge.free(), labelMedium = labelMedium.free(), labelSmall = labelSmall.free(),
    )
}

/** The font scale already set by a [SimpleTheme] around this one: it must not be applied twice. */
private val LocalAppliedScale = staticCompositionLocalOf { 0f }

/**
 * The largest font scale that still leaves room for whole words, by width of the screen (ADR 0013). The texts here already start at 24 sp,
 * almost twice the usual size: with the phone's largest letters on top, a line held two words and sentences were cut. Everything stays
 * larger than in the phone's other applications.
 */
internal fun largestFontScale(screenWidthDp: Int): Float = when {
    screenWidthDp < 340 -> 1.3f
    screenWidthDp < 400 -> 1.5f
    screenWidthDp < 600 -> 1.7f
    else -> 2f
}

@Composable
fun SimpleTheme(fill: Boolean = true, content: @Composable () -> Unit) {
    val config = LocalThemeConfig.current
    val density = LocalDensity.current
    val applied = LocalAppliedScale.current
    // fontScale multiplies the system font scale and is validated >= 1: text never gets smaller than the 24 sp baseline.
    // Already applied by an outer SimpleTheme: kept. A dialog starts again from the phone's own scale, which is then not the applied one.
    val scale = if (applied == density.fontScale) applied else minOf(density.fontScale * config.fontScale, largestFontScale(LocalConfiguration.current.screenWidthDp))
    CompositionLocalProvider(LocalDensity provides Density(density.density, scale), LocalAppliedScale provides scale) {
        MaterialTheme(colorScheme = config.toColorScheme(), typography = Typography().simple()) {
            if (!fill) return@MaterialTheme content() // a dialog over a screen that is already drawn
            // Explicit opaque background: text must never depend on the window theme or the system dark mode.
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                // Android 15+ draws edge-to-edge: keep content clear of the status/navigation bars and cutouts.
                Box(Modifier.fillMaxSize().safeDrawingPadding()) { content() }
            }
        }
    }
}
