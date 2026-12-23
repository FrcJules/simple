package app.simple.launcher

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.simple.launcher.photos.ContactPhotoStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** The home screen reads names and photos again only when this counter moved: every way to change them must move it. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PeopleChangesTest {
    private val context: Context get() = ApplicationProvider.getApplicationContext()

    private fun moves(change: () -> Unit) {
        val before = PeopleChanges.version
        change()
        assertNotEquals(before, PeopleChanges.version)
    }

    @Test fun choosingAPersonIsSeen() = moves { FavoritesStore(context).toggle(7) }

    @Test fun removingAPhotoIsSeen() = moves { ContactPhotoStore(context).remove(7) }

    @Test fun erasingEveryPhotoIsSeen() = moves { ContactPhotoStore(context).clearAll() }

    @Test fun readingChangesNothing() {
        val before = PeopleChanges.version
        FavoritesStore(context).ids()
        ContactPhotoStore(context).uriFor(7)
        assertEquals(before, PeopleChanges.version)
    }
}
