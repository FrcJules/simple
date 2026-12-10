package app.simple.launcher.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.simple.launcher.R
import app.simple.launcher.config.ThemeConfig
import app.simple.launcher.config.ThemePreset

/**
 * Family settings: one row per ready-made palette, showing its own colours, in the style of [SettingsMenuItem].
 * The chosen one has a thick outline *and* a tick with the word "Choisi" (never the colour alone). When the stored colours
 * come from an imported file and match no palette, a first row says so, so nothing looks lost.
 */
@Composable
fun ThemePresetPicker(selected: ThemePreset?, onSelect: (ThemePreset) -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (selected == null) {
            PresetRow(stringResource(R.string.setup_colors_custom), hint = null, theme = null, isSelected = true, Modifier.semantics(mergeDescendants = true) {})
        }
        ThemePreset.entries.forEach { preset ->
            val isSelected = preset == selected
            PresetRow(
                stringResource(preset.label),
                preset.hint?.let { stringResource(it) },
                preset.theme,
                isSelected,
                Modifier.selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(preset) }),
            )
        }
    }
}

@Composable
private fun PresetRow(label: String, hint: String?, theme: ThemeConfig?, isSelected: Boolean, modifier: Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    Card(
        modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerHighest),
        border = if (isSelected) BorderStroke(4.dp, ink) else null,
    ) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (theme != null) Miniature(theme)
            Column(Modifier.weight(1f)) {
                Text(label, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                if (hint != null) Text(hint, fontSize = 16.sp)
                if (isSelected) {
                    // The radio role already tells TalkBack "sélectionné": the visible tick and word are for the eyes only.
                    Row(Modifier.clearAndSetSemantics {}, verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(24.dp))
                        Text(stringResource(R.string.setup_colors_chosen), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/** What the senior will read: "Aa" in the text colour on a tile, beside the main colour, on the palette's background. */
@Composable
private fun Miniature(t: ThemeConfig) {
    val shape = RoundedCornerShape(10.dp)
    Box(
        Modifier.size(width = 88.dp, height = 48.dp).background(Color(t.background), shape).border(1.dp, MaterialTheme.colorScheme.onSurface, shape),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(width = 44.dp, height = 34.dp).background(Color(t.tile), RoundedCornerShape(8.dp)), contentAlignment = Alignment.Center) {
                Text("Aa", color = Color(t.text), fontSize = 18.sp, fontWeight = FontWeight.Bold)
            }
            Box(Modifier.size(24.dp).background(Color(t.primary), CircleShape))
        }
    }
}
