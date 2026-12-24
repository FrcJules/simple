package app.simple.launcher.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.junit4.createComposeRule
import app.simple.launcher.config.ThemeConfig
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
class FontScaleTest {
    @get:Rule val rule = createComposeRule()

    private fun scale(family: Float = 1f, nested: Boolean = false): Float {
        var seen = 0f
        rule.setContent {
            CompositionLocalProvider(LocalThemeConfig provides ThemeConfig.Default.copy(fontScale = family)) {
                SimpleTheme { if (nested) SimpleTheme { seen = LocalDensity.current.fontScale } else seen = LocalDensity.current.fontScale }
            }
        }
        rule.waitForIdle()
        return seen
    }

    @Test @Config(sdk = [35], qualifiers = "w320dp-h650dp-xhdpi", fontScale = 2f)
    fun theLargestLettersOnTheNarrowestScreenLeaveRoomForWords() = assertEquals(1.3f, scale(), 0f)

    @Test @Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi", fontScale = 1.3f)
    fun anOrdinaryLargeFontIsLeftAlone() = assertEquals(1.3f, scale(), 0f)

    @Test @Config(sdk = [35], qualifiers = "w411dp-h891dp-xhdpi")
    fun theFamilysSizeIsAppliedOnceInNestedThemes() = assertEquals(1.2f, scale(family = 1.2f, nested = true), 0f)
}
