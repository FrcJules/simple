package app.simple.launcher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.ScrollableState
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.simple.launcher.R
import kotlinx.coroutines.launch

/**
 * Moves through a list longer than the screen without knowing the scrolling gesture: one arrow in each right-hand corner, there only when
 * it leads somewhere. [page]: the height of what is in view, in pixels; an arrow moves a little less, so the last line read stays in view.
 */
@Composable
internal fun BoxScope.ScrollArrows(list: ScrollableState, page: () -> Int) {
    val up by remember(list) { derivedStateOf { list.canScrollBackward } }
    val down by remember(list) { derivedStateOf { list.canScrollForward } }
    val scope = rememberCoroutineScope()
    if (up) Arrow(Icons.Filled.ArrowUpward, stringResource(R.string.scroll_up), Modifier.align(Alignment.TopEnd)) { scope.launch { list.animateScrollBy(-page() * PART) } }
    if (down) Arrow(Icons.Filled.ArrowDownward, stringResource(R.string.scroll_down), Modifier.align(Alignment.BottomEnd)) { scope.launch { list.animateScrollBy(page() * PART) } }
}

/** Filled, with a light rim: it lies on the list, whose cards may have the same colour. */
@Composable
private fun Arrow(icon: ImageVector, name: String, modifier: Modifier, onClick: () -> Unit) = Button(
    onClick, modifier.size(64.dp).semantics { contentDescription = name }, contentPadding = PaddingValues(0.dp),
    border = BorderStroke(2.dp, MaterialTheme.colorScheme.onPrimary),
) { Icon(icon, contentDescription = null, modifier = Modifier.size(36.dp)) }

private const val PART = 0.8f
