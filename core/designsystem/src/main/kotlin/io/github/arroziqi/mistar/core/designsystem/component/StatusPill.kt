package io.github.arroziqi.mistar.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.arroziqi.mistar.core.designsystem.theme.MistarColors

enum class PillTone { Neutral, Good, Warning, Error }

/** One-line status at the top of the measuring screen, with a coloured dot for the state. */
@Composable
fun StatusPill(text: String, tone: PillTone, modifier: Modifier = Modifier) {
    val dot by animateColorAsState(
        when (tone) {
            PillTone.Neutral -> MistarColors.Mist
            PillTone.Good -> MistarColors.Volt
            PillTone.Warning -> MistarColors.Amber
            PillTone.Error -> MistarColors.Coral
        },
        label = "pill-dot",
    )
    GlassPanel(modifier = modifier, shape = CircleShape) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.size(8.dp).background(dot, CircleShape))
            Text(text, style = MaterialTheme.typography.labelLarge, color = MistarColors.Paper)
        }
    }
}
