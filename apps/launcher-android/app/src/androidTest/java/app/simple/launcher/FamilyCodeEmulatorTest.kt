package app.simple.launcher

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.platform.app.InstrumentationRegistry
import app.simple.launcher.security.FamilyLock
import org.junit.After
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test

/** The family code is optional (ADR 0013): without one the settings open at once; with one they ask for it. */
class FamilyCodeEmulatorTest {
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext
    @get:Rule val rule = createEmptyComposeRule()
    private var activity: Activity? = null

    @Before
    fun noCodeYet() {
        context.getSharedPreferences("family_lock", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun close() {
        activity?.let { a -> InstrumentationRegistry.getInstrumentation().runOnMainSync { a.finish() } }
        context.getSharedPreferences("family_lock", Context.MODE_PRIVATE).edit().clear().commit()
    }

    private fun open() {
        val intent = Intent(context, SetupActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        activity = InstrumentationRegistry.getInstrumentation().startActivitySync(intent)
    }

    @Test
    fun withoutACodeTheSettingsOpenAtOnce() {
        open()
        rule.onNodeWithText("Premiers pas").assertIsDisplayed()
        assertFalse(FamilyLock(context).isSet())
    }

    @Test
    fun withACodeNothingIsShownBeforeIt() {
        FamilyLock(context).set("258036")
        open()
        rule.onNodeWithText("Réglages famille : entrez le code").assertIsDisplayed()
        rule.onNodeWithText("Premiers pas").assertDoesNotExist()
    }
}
