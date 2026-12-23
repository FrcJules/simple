package app.simple.launcher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Who "À l'aide" offers to call. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HelpersTest {
    private val store = FavoritesStore(ApplicationProvider.getApplicationContext<Context>())
    private fun person(id: Long, number: String = "060000000$id") = Contact(id, "Personne $id", number, null)
    private val people = (1L..5L).map { person(it) }
    private val shown = people.map { it.id }.toSet()

    @Test
    fun atMostThreePeopleAndTheyCanBeRemoved() {
        listOf(1L, 2L, 3L).forEach { assertTrue(store.toggleHelper(it, shown)) }
        assertFalse(store.toggleHelper(4, shown))
        assertEquals(setOf(1L, 2L, 3L), store.helpers())
        assertTrue(store.toggleHelper(1, shown))
        assertTrue(store.toggleHelper(4, shown))
        assertEquals(setOf(2L, 3L, 4L), store.helpers())
    }

    @Test
    fun someoneHiddenOrForgottenIsNoLongerKeptAsAHelper() {
        store.toggle(1)
        store.toggle(2)
        store.toggleHelper(1, shown)
        store.toggleHelper(2, shown)
        store.toggle(1)
        assertEquals(setOf(2L), store.helpers())
        store.clear()
        assertTrue(store.helpers().isEmpty() && store.ids().isEmpty())
    }

    /** Otherwise three people hidden since would block the choice, with nothing on the screen to explain it. */
    @Test
    fun peopleNoLongerShownDoNotTakeAPlace() {
        listOf(1L, 2L, 3L).forEach { store.toggleHelper(it, shown) }
        assertTrue(store.toggleHelper(4, setOf(4L, 5L)))
        assertEquals(setOf(4L), store.helpers())
    }

    @Test
    fun theFamilysChoiceIsShownAndWithoutOneTheTileStillWorks() {
        assertEquals(listOf(2L, 5L), FavoritesStore.toCall(people, setOf(5L, 2L)).map { it.id })
        assertEquals(listOf(1L, 2L, 3L), FavoritesStore.toCall(people, emptySet()).map { it.id })
        assertEquals(listOf(1L, 2L, 3L), FavoritesStore.toCall(people, setOf(99L)).map { it.id })
    }

    @Test
    fun someoneWithoutAUsableNumberIsNeverOffered() =
        assertEquals(listOf(2L), FavoritesStore.toCall(listOf(person(1, ""), person(2)), setOf(1L)).map { it.id })
}
