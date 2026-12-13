package io.github.arroziqi.mistar.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import io.github.arroziqi.mistar.core.designsystem.theme.MistarColors

data class ModeOption<T>(val value: T, val label: String, val icon: ImageVector)

/** A glass segmented control. The selected segment fills with the accent. */
@Composable
fun <T> ModeSwitcher(
    options: List<ModeOption<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    GlassPanel(modifier = modifier, shape = CircleShape) {
        Row(Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            options.forEach { option ->
                val isSelected = option.value == selected
                val container by animateColorAsState(
                    if (isSelected) MistarColors.Volt else MistarColors.Glass.copy(alpha = 0f),
                    label = "segment",
                )
                val content = if (isSelected) MistarColors.Ink else MistarColors.Paper
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(container)
                        .clickable(role = Role.Tab) { onSelect(option.value) }
                        .semantics { this.selected = isSelected }
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(option.icon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
                    Text(option.label, style = MaterialTheme.typography.labelLarge, color = content)
                }
            }
        }
    }
}
