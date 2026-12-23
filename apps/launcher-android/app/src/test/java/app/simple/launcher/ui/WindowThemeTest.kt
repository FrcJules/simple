package app.simple.launcher.ui

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.simple.launcher.R
import app.simple.launcher.config.ThemeConfig
import app.simple.launcher.config.ThemePreset
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class WindowThemeTest {
    /** Android's clock and battery icons are dark on these palettes, light on the others. */
    @Test fun systemIconsFollowThePalette() =
        assertEquals(setOf(ThemePreset.CHESTNUT, ThemePreset.NIGHT_BLUE, ThemePreset.FIR), ThemePreset.entries.filter { hasLightBackground(it.theme) }.toSet())

    /** Drawn by Android before our first frame: another colour would flash at every start. */
    @Test fun startWindowHasTheDefaultBackground() =
        assertEquals(ThemeConfig.Default.background, ApplicationProvider.getApplicationContext<Context>().getColor(R.color.window_background))
}
