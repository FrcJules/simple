package app.simple.launcher.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.simple.launcher.Contact
import app.simple.launcher.messages.MessageItem
import app.simple.launcher.messages.StoredMessage
import app.simple.launcher.notifications.Channel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "fr-rFR-w411dp-h891dp-xxhdpi")
class ConversationLayoutTest {
    @get:Rule val rule = createComposeRule()

    private val now = 1_800_000_000_000L
    private val marie = Contact(1, "Marie", "0600000001", null)
    private val item = MessageItem(StoredMessage("1", "Marie", Channel.SMS, "Bonjour papa", now - 60_000, false, address = "0600000001"), marie, unread = 1)

    /** Height of the "Écouter" button when the conversation has [height] to itself. */
    private fun listenHeight(height: Dp): Dp {
        rule.setContent {
            Box(Modifier.size(360.dp, height)) {
                ConversationScreen(item, listOf(item.message), now, canDictate = true, notice = null, onListen = {}, onReply = {}, onBack = {})
            }
        }
        val bounds = rule.onNode(hasText("Écouter") and hasClickAction()).getUnclippedBoundsInRoot()
        return bounds.bottom - bounds.top
    }

    @Test
    fun aShortScreenGivesTheMessagesMoreRoom() {
        val h = listenHeight(600.dp) // e.g. a 360 × 640 dp phone, minus the system bars
        assertTrue("got $h", h >= 72.dp && h < 88.dp)
    }

    @Test
    fun olderMessagesAreOneTouchAwayAndSoIsTheWayBack() {
        val long = (1..20).map { StoredMessage("$it", "Marie", Channel.SMS, "Message $it", now - (21 - it) * 60_000L, true, address = "0600000001") }
        rule.setContent { ConversationScreen(item, long, now, canDictate = true, notice = null, onListen = {}, onReply = {}, onBack = {}) }
        rule.onNodeWithText("Message 20").assertIsDisplayed()
        rule.onNodeWithText("Plus récents", useUnmergedTree = true).assertDoesNotExist()
        rule.onNodeWithText("Plus anciens", useUnmergedTree = true).performClick()
        rule.onNodeWithText("Message 20").assertDoesNotExist()
        rule.onNodeWithText("Plus récents", useUnmergedTree = true).performClick()
        rule.onNodeWithText("Message 20").assertIsDisplayed()
    }

    /** On a small screen the arrow stays under the finger: touching it again goes further up, never back down. */
    @Test
    fun onAShortScreenTheArrowUpNeverMoves() {
        val long = (1..40).map { StoredMessage("$it", "Marie", Channel.SMS, "Message $it", now - (41 - it) * 60_000L, true, address = "0600000001") }
        rule.setContent {
            Box(Modifier.size(320.dp, 568.dp)) { ConversationScreen(item, long, now, canDictate = true, notice = null, onListen = {}, onReply = {}, onBack = {}) }
        }
        val before = rule.onNodeWithContentDescription("Plus anciens").getUnclippedBoundsInRoot()
        rule.onNodeWithContentDescription("Plus récents").assertDoesNotExist()
        rule.onNodeWithContentDescription("Plus anciens").performClick()
        assertEquals(before, rule.onNodeWithContentDescription("Plus anciens").getUnclippedBoundsInRoot())
        rule.onNodeWithContentDescription("Plus récents").performClick()
        rule.onNodeWithText("Message 40").assertIsDisplayed()
    }

    @Test
    fun aShortConversationHasNoSuchButton() {
        rule.setContent { ConversationScreen(item, listOf(item.message), now, canDictate = true, notice = null, onListen = {}, onReply = {}, onBack = {}) }
        rule.onNodeWithText("Plus anciens", useUnmergedTree = true).assertDoesNotExist()
    }

    @Test
    fun aTallScreenKeepsTheBigButtons() {
        assertTrue(listenHeight(860.dp) >= 88.dp)
    }
}
