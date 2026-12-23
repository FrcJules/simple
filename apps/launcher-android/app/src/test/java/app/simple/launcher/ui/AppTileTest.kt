package app.simple.launcher.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import app.simple.launcher.apps.AppInfo
import app.simple.launcher.config.HomeConfig
import app.simple.launcher.config.TileAction
import app.simple.launcher.config.TileConfig
import app.simple.launcher.config.TileIcon
import app.simple.launcher.config.UiConfig
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The name and icon of an app tile are read in the background: meanwhile the tile must not claim that the app is gone. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "fr-rFR-w411dp-h891dp-xxhdpi")
class AppTileTest {
    @get:Rule val rule = createComposeRule()
    private val config = UiConfig.Default.copy(home = HomeConfig(1, listOf(TileConfig("a", TileAction.APP, null, TileIcon.APPS, "com.example.app"))))

    private fun show(info: AppInfo?) = rule.setContent { HomeScreen("Jean-Pierre", config = config, appInfo = { info }) }

    @Test fun beingReadIsNotGone() {
        show(AppInfo.Loading)
        rule.onNodeWithText("Application absente").assertDoesNotExist()
        rule.onNodeWithText("Application").assertIsDisplayed()
    }

    @Test fun goneIsSaid() {
        show(null)
        rule.onNodeWithText("Application absente").assertIsDisplayed()
    }
}
