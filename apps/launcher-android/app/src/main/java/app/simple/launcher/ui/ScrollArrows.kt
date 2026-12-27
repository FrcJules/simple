package app.simple.launcher.ui

import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.simple.launcher.R
import kotlinx.coroutines.launch

/**
 * Moves through a list longer than the screen without knowing the scrolling gesture: a row of its own under the list, never over it (an
 * arrow that hides a name, or goes away under the finger, makes one touch somebody to call). Absent when everything is in view; each arrow
 * is there only when it leads somewhere, and keeps its side. [page]: the height in view, in pixels; an arrow moves a little less, so the last line read stays.
 */
@Composable
internal fun ScrollArrows(list: ScrollableState, page: () -> Int) {
    val up by remember(list) { derivedStateOf { list.canScrollBackward } }
    val down by remember(list) { derivedStateOf { list.canScrollForward } }
    if (!up && !down) return
    val scope = rememberCoroutineScope()
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Arrow(up, Icons.Filled.ArrowUpward, stringResource(R.string.scroll_up)) { scope.launch { list.animateScrollBy(-page() * PART) } }
        Arrow(down, Icons.Filled.ArrowDownward, stringResource(R.string.scroll_down)) { scope.launch { list.animateScrollBy(page() * PART) } }
    }
}

@Composable
private fun RowScope.Arrow(shown: Boolean, icon: ImageVector, name: String, onClick: () -> Unit) {
    val place = Modifier.weight(1f).height(64.dp)
    if (!shown) Spacer(place)
    else SecondaryButton(onClick, place.semantics { contentDescription = name }, contentPadding = PaddingValues(0.dp)) { Icon(icon, contentDescription = null, modifier = Modifier.size(36.dp)) }
}

private const val PART = 0.8f
