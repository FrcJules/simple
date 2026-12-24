package app.simple.launcher

import androidx.compose.ui.test.performScrollTo
import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.platform.app.InstrumentationRegistry
import app.simple.launcher.security.LegacyHubCleanup
import app.simple.launcher.security.SecretBox
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource

/** The real Android Keystore, and the real "Réglages famille" activity behind its code. */
class SecurityEmulatorTest {
    private val context: Context get() = InstrumentationRegistry.getInstrumentation().targetContext

    /** Runs before the activity is launched (a @Before would run after): every test starts with no family code. */
    @get:Rule(order = 0)
    val noCodeYet = object : ExternalResource() {
        override fun before() {
            context.getSharedPreferences("family_lock", Context.MODE_PRIVATE).edit().clear().commit()
        }
    }

    @get:Rule(order = 1) val rule = createAndroidComposeRule<SetupActivity>()

    @Test
    fun theRealKeystoreSealsAndOpensASecret() {
        val box = SecretBox.forKeystore("simple-test")
        assertNotNull("this emulator must have a usable Keystore", box)
        val sealed = box!!.seal("0123456789abcdef0123")!!
        assertFalse(sealed.contains("0123456789"))
        assertEquals("0123456789abcdef0123", box.open(sealed))
        assertNull(box.open(sealed.dropLast(4) + "AAAA")) // altered
        SecretBox.deleteKey("simple-test")
    }

    @Test
    fun theOldPairingAndItsKeyAreRemovedFromTheRealPhone() {
        val context = androidx.test.platform.app.InstrumentationRegistry.getInstrumentation().targetContext
        // As an earlier version left them: a Keystore key and the pairing preferences; and not cleaned yet.
        SecretBox.keystoreKey(LegacyHubCleanup.PAIRING_KEY_ALIAS)
        context.getSharedPreferences(LegacyHubCleanup.PAIRING_PREFS, android.content.Context.MODE_PRIVATE).edit().putString("token", "x").commit()
        context.getSharedPreferences("profile", android.content.Context.MODE_PRIVATE).edit().remove("legacy_hub_data_removed").commit()
        LegacyHubCleanup(context).runOnce()
        assertFalse(java.io.File(context.dataDir, "shared_prefs/${LegacyHubCleanup.PAIRING_PREFS}.xml").exists())
        val store = java.security.KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        assertFalse(store.containsAlias(LegacyHubCleanup.PAIRING_KEY_ALIAS))
    }

    private fun openTheCodeScreen() = rule.onNodeWithText("Facultatif : aucun code").performScrollTo().performClick()

    @Test
    fun theFamilySettingsAskForANewCodeThenForThatCode() {
        // optional: chosen from the settings, which are open until then
        openTheCodeScreen()
        rule.onNodeWithText("Choisissez un code famille").assertIsDisplayed()
        rule.onNodeWithText("Ces réglages sont réservés à la famille.").assertIsDisplayed()
        rule.onNodeWithText("Code famille").performTextInput("258036")
        rule.onNodeWithText("Répétez le code").performTextInput("258136")
        rule.onNodeWithText("Valider").performClick()
        rule.onNodeWithText("Les deux codes ne sont pas pareils.").assertIsDisplayed()
        rule.onNodeWithText("Répétez le code").performTextInput("258036")
        rule.onNodeWithText("Valider").performClick()
        // now the settings themselves are shown (the code is hashed in the background first, slow on purpose)
        rule.waitUntil(10_000) { rule.onAllNodesWithText("Ne plus demander de code").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Ne plus demander de code").assertIsDisplayed()
        // with the real Keystore the hash is stored sealed, never as is
        val prefs = context.getSharedPreferences("family_lock", Context.MODE_PRIVATE)
        assertTrue(prefs.contains("sealed") && !prefs.contains("hash"))
        assertEquals(app.simple.launcher.security.FamilyLock.Result.Ok, app.simple.launcher.security.FamilyLock(context).verify("258036"))
    }

    @Test
    fun anObviousCodeIsRefusedAtFirstUse() {
        openTheCodeScreen()
        rule.onNodeWithText("Code famille").performTextInput("123456")
        rule.onNodeWithText("Répétez le code").performTextInput("123456")
        rule.onNodeWithText("Valider").performClick()
        rule.onNodeWithText("Ce code est trop simple (111111, 123456…). Choisissez-en un autre.").assertIsDisplayed()
        assertFalse(context.getSharedPreferences("family_lock", Context.MODE_PRIVATE).let { it.contains("hash") || it.contains("sealed") })
    }
}
