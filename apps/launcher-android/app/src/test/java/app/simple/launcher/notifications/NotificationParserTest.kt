package app.simple.launcher.notifications

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test

class NotificationParserTest {
    private fun n(pkg: String, title: String?, text: String?, category: String? = "msg") = RawNotification(pkg, title, text, category)

    @Test
    fun googleDialerLabelInTitleCallerInText() =
        assertEquals(Incoming.MissedCall("Marie"), NotificationParser.parse(n("com.google.android.dialer", "Appel manqué", "Marie", null)))

    @Test
    fun callerInTitleLabelInText() =
        assertEquals(Incoming.MissedCall("Marie"), NotificationParser.parse(n("com.samsung.android.dialer", "Marie", "Missed call", null)))

    @Test
    fun missedCallCategoryAloneUsesTitle() =
        assertEquals(Incoming.MissedCall("Paul"), NotificationParser.parse(n("com.android.server.telecom", "Paul", "", "missed_call")))

    @Test
    fun ordinaryDialerNotificationIsIgnored() =
        assertNull(NotificationParser.parse(n("com.google.android.dialer", "Appel en cours", "Marie", null)))

    @Test
    fun missedCallWithoutCallerIsIgnored() =
        assertNull(NotificationParser.parse(n("com.google.android.dialer", "Appel manqué", "", null)))

    @Test
    fun whatsappMessage() =
        assertEquals(
            Incoming.Message("Jules", Channel.WHATSAPP, "Salut papa !"),
            NotificationParser.parse(n("com.whatsapp", "Jules", "Salut papa !")),
        )

    @Test
    fun whatsappUnreadCountSuffixIsStripped() =
        assertEquals(
            Incoming.Message("Famille", Channel.WHATSAPP, "Marie: coucou"),
            NotificationParser.parse(n("com.whatsapp", "Famille (3 messages)", "Marie: coucou")),
        )

    @Test
    fun whatsappAppSummaryIsIgnored() = assertNull(NotificationParser.parse(n("com.whatsapp", "WhatsApp", "3 nouveaux messages")))

    @Test
    fun smsMessage() =
        assertEquals(
            Incoming.Message("Marie", Channel.SMS, "Je passe à 15h"),
            NotificationParser.parse(n("com.google.android.apps.messaging", "Marie", "Je passe à 15h")),
        )

    @Test
    fun longTextIsTruncated() {
        val m = NotificationParser.parse(n("com.android.mms", "Marie", "x".repeat(900))) as Incoming.Message
        assertEquals(NotificationParser.MAX_TEXT, m.text.length)
    }

    @Test
    fun otherAppsAreNeverParsed() {
        assertNull(NotificationParser.parse(n("com.bank.app", "Votre solde", "1234 €")))
        assertNull(NotificationParser.parse(n("com.example.news", "Appel manqué", "Marie")))
    }

    @Test
    fun nonConversationNotificationsFromWatchedAppsAreIgnored() {
        assertNull(NotificationParser.parse(n("com.whatsapp", "Marie", "Envoi en cours…", "progress")))
        assertNull(NotificationParser.parse(n("com.google.android.apps.messaging", "Promo", "-50 % aujourd'hui", "promo")))
        assertNull(NotificationParser.parse(n("com.android.mms", "Marie", "Salut", null)))
    }

    @Test
    fun onlyWhitelistedPackagesAreWatched() {
        assertEquals(true, NotificationParser.isWatched("com.whatsapp"))
        assertEquals(false, NotificationParser.isWatched("com.bank.app"))
    }

    @Test
    fun knownMessagingAppsAreRecognisedAsSmsApps() {
        assertEquals(true, NotificationParser.isSmsApp("com.google.android.apps.messaging"))
        assertEquals(true, NotificationParser.isSmsApp("com.android.messaging"))
        assertEquals(false, NotificationParser.isSmsApp("com.whatsapp")) // WhatsApp is not an SMS app
        assertEquals(false, NotificationParser.isSmsApp("com.bank.app"))
    }

    @Test
    fun thePhoneAppIsWatchedForMissedCalls() {
        listOf("com.google.android.dialer", "com.samsung.android.dialer", "com.android.server.telecom", "com.whatsapp").forEach { assertTrue(it, NotificationParser.isWatched(it)) }
        assertFalse(NotificationParser.isWatched("com.bank.app"))
    }

    @Test
    fun whatsappMissedCalls() {
        assertEquals(Incoming.MissedCall("Marie"), NotificationParser.parse(n("com.whatsapp", "Marie", "Appel vocal manqué", "missed_call")))
        assertEquals(Incoming.MissedCall("Marie"), NotificationParser.parse(n("com.whatsapp", "Marie", "Appel vidéo manqué", null)))
        assertEquals(Incoming.MissedCall("Marie"), NotificationParser.parse(n("com.whatsapp", "Missed voice call", "Marie", null)))
        assertNull(NotificationParser.parse(n("com.whatsapp", "Marie", "Appel vocal entrant", "call")))
    }

    /** Somebody writing about a missed call is a message like any other. */
    @Test
    fun aMessageAboutAMissedCallStaysAMessage() =
        assertEquals(Incoming.Message("Marie", Channel.WHATSAPP, "Appel manqué papa !"), NotificationParser.parse(n("com.whatsapp", "Marie", "Appel manqué papa !")))

    @Test
    fun invisibleCharactersAroundANumberAreRemoved() =
        assertEquals(Incoming.MissedCall("06 12 34 56 78"), NotificationParser.parse(n("com.google.android.dialer", "Appel manqué", "\u202A06 12 34 56 78\u202C", null)))

    private fun phone(title: String, text: String, category: String? = null) = NotificationParser.parse(n("com.google.android.dialer", title, text, category))

    @Test
    fun missedCallsInTheirOtherForms() {
        assertEquals(Incoming.MissedCall("Marie"), phone("Appel en absence", "Marie"))
        assertEquals(Incoming.MissedCall("Marie"), phone("2 appels en absence", "Marie"))
        assertEquals(Incoming.MissedCall("Marie Dupont"), phone("Appel manqué", "Marie\nDupont"))
        assertEquals(Incoming.MissedCall("Marie"), phone("Marie", "", "missed_call"))
    }

    /** "Paul" and "Paul (2)" can be two contacts: a name is never shortened into somebody else's. */
    @Test
    fun aNameIsKeptWhole() = assertEquals(Incoming.MissedCall("Paul (2)"), phone("Appel manqué", "Paul (2)"))

    @Test
    fun aSummaryNamesNobody() {
        assertNull(phone("Appels manqués", "3 appels manqués"))
        assertNull(phone("3 missed calls", "Missed calls"))
    }

    /** In a language we do not know, nothing tells the label from the caller: better nothing than "Verpasster Anruf a appelé". */
    @Test
    fun anUnknownLabelIsNotTakenForACaller() = assertNull(phone("Verpasster Anruf", "Marie", "missed_call"))

    @Test
    fun aGroupCallIsNotSomebodyToCallBack() {
        assertNull(NotificationParser.parse(n("com.whatsapp", "Famille", "Appel vocal de groupe manqué", "missed_call")))
        assertNull(NotificationParser.parse(n("com.whatsapp", "Family", "Missed group video call", null)))
    }
}
