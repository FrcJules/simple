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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.simple.launcher.R
import app.simple.launcher.config.ThemePreset

/**
 * Family settings: one row per ready-made palette, showing its own colours. The chosen one has a thick outline *and*
 * the word "Choisi" (never the colour alone).
 */
@Composable
fun ThemePresetPicker(selected: ThemePreset?, onSelect: (ThemePreset) -> Unit, modifier: Modifier = Modifier) {
    val ink = MaterialTheme.colorScheme.onSurface
    Column(modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        ThemePreset.entries.forEach { preset ->
            val isSelected = preset == selected
            Surface(
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(if (isSelected) 4.dp else 2.dp, ink),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 64.dp)
                    .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(preset) }),
            ) {
                Row(Modifier.padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Swatches(preset)
                    Column(Modifier.weight(1f)) {
                        Text(stringResource(preset.label), fontSize = 18.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                        if (isSelected) Text("✓ " + stringResource(R.string.setup_colors_chosen), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

/** A miniature of the palette: its background with a tile and the main colour on it. */
@Composable
private fun Swatches(preset: ThemePreset) {
    val t = preset.theme
    Box(
        Modifier
            .size(width = 72.dp, height = 44.dp)
            .background(Color(t.background), RoundedCornerShape(10.dp))
            .border(1.dp, MaterialTheme.colorScheme.onSurface, RoundedCornerShape(10.dp)),
        contentAlignment = Alignment.Center,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(Modifier.size(24.dp).background(Color(t.tile), CircleShape).border(1.dp, Color(t.text), CircleShape))
            Box(Modifier.size(24.dp).background(Color(t.primary), CircleShape))
        }
    }
}
