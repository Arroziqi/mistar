package io.github.arroziqi.mistar.core.designsystem.component

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import io.github.arroziqi.mistar.core.designsystem.theme.MistarColors
import io.github.arroziqi.mistar.core.measure.geometry.PlanPoint

/** Draws a saved measurement (already flattened by `PlanView`) as a small diagram. */
@Composable
fun ShapeThumbnail(
    points: List<PlanPoint>,
    closed: Boolean,
    modifier: Modifier = Modifier,
    color: Color = MistarColors.Volt,
    fill: Color = MistarColors.Aqua.copy(alpha = 0.18f),
) {
    Canvas(modifier) {
        if (points.isEmpty()) return@Canvas
        val inset = 6.dp.toPx()
        val side = minOf(size.width, size.height) - inset * 2
        val left = (size.width - side) / 2
        val top = (size.height - side) / 2
        val offsets = points.map { Offset(left + it.u * side, top + it.v * side) }

        val path = Path().apply {
            moveTo(offsets.first().x, offsets.first().y)
            offsets.drop(1).forEach { lineTo(it.x, it.y) }
            if (closed) close()
        }
        if (closed) drawPath(path, fill)
        drawPath(path, color, style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
        offsets.forEach { drawCircle(MistarColors.Paper, radius = 3.dp.toPx(), center = it) }
    }
}
