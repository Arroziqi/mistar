package io.github.arroziqi.mistar.feature.measure.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.arroziqi.mistar.core.ar.ReticleKind
import io.github.arroziqi.mistar.core.designsystem.theme.MistarColors
import io.github.arroziqi.mistar.core.measure.geometry.ScreenPoint
import io.github.arroziqi.mistar.feature.measure.MeasureUiState

/**
 * Draws pins, lines, labels, the area fill, the height guide and the aiming lens over the camera.
 *
 * Positions arrive in camera-view pixels, which match this canvas because both fill the same box.
 */
@Composable
internal fun MeasureOverlay(overlay: MeasureUiState.Overlay, modifier: Modifier = Modifier) {
    val textMeasurer = rememberTextMeasurer()
    Canvas(modifier) {
        if (overlay.fill.isNotEmpty()) drawFill(overlay.fill)
        overlay.guide?.let { drawGuide(it.bottom.offset, it.top.offset) }
        overlay.segments.forEach { drawSegment(it) }
        overlay.pins.forEach { drawPin(it) }
        overlay.segments.forEach { drawLabel(textMeasurer, it) }
        drawLens(overlay.reticle)
    }
}

private val ScreenPoint.offset get() = Offset(x, y)

private fun DrawScope.drawFill(corners: List<ScreenPoint>) {
    val path = Path().apply {
        moveTo(corners.first().x, corners.first().y)
        corners.drop(1).forEach { lineTo(it.x, it.y) }
        close()
    }
    drawPath(path, MistarColors.Aqua.copy(alpha = 0.16f))
}

private fun DrawScope.drawGuide(bottom: Offset, top: Offset) {
    drawLine(
        color = MistarColors.Aqua.copy(alpha = 0.8f),
        start = bottom,
        end = top,
        strokeWidth = 2.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 6.dp.toPx())),
    )
}

private fun DrawScope.drawSegment(segment: MeasureUiState.OverlaySegment) {
    // A dark halo under every line keeps it visible on bright floors and white walls.
    drawLine(Color.Black.copy(alpha = 0.35f), segment.start.offset, segment.end.offset, 6.dp.toPx(), StrokeCap.Round)
    drawLine(
        color = if (segment.live) MistarColors.Paper else MistarColors.Volt,
        start = segment.start.offset,
        end = segment.end.offset,
        strokeWidth = 3.dp.toPx(),
        cap = StrokeCap.Round,
        pathEffect = if (segment.live) PathEffect.dashPathEffect(floatArrayOf(10.dp.toPx(), 7.dp.toPx())) else null,
    )
}

private fun DrawScope.drawPin(pin: MeasureUiState.OverlayPin) {
    val radius = if (pin.highlighted) 14.dp.toPx() else 9.dp.toPx()
    drawCircle(Color.Black.copy(alpha = 0.35f), radius + 2.dp.toPx(), pin.at.offset)
    drawCircle(MistarColors.Volt, radius, pin.at.offset, style = Stroke(3.dp.toPx()))
    drawCircle(MistarColors.Paper, 3.5.dp.toPx(), pin.at.offset)
}

private fun DrawScope.drawLabel(measurer: TextMeasurer, segment: MeasureUiState.OverlaySegment) {
    val layout = measurer.measure(
        segment.label,
        TextStyle(
            color = if (segment.live) MistarColors.Ink else MistarColors.Paper,
            fontSize = 13.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
        ),
    )
    val padH = 8.dp.toPx()
    val padV = 4.dp.toPx()
    val w = layout.size.width + padH * 2
    val h = layout.size.height + padV * 2
    val mid = Offset((segment.start.x + segment.end.x) / 2f, (segment.start.y + segment.end.y) / 2f)
    val topLeft = Offset(mid.x - w / 2f, mid.y - h / 2f)
    drawRoundRect(
        color = if (segment.live) MistarColors.Volt else MistarColors.Ink.copy(alpha = 0.85f),
        topLeft = topLeft,
        size = Size(w, h),
        cornerRadius = CornerRadius(h / 2f),
    )
    drawText(layout, topLeft = Offset(topLeft.x + padH, topLeft.y + padV))
}

/**
 * The aiming lens: a ring with tick marks. Solid on a detected plane, dashed when extrapolated onto
 * the locked surface, aqua on the height guide, filled when the next tap closes the shape.
 * Without a target it shrinks to a faint cross at the centre of the screen.
 */
private fun DrawScope.drawLens(reticle: MeasureUiState.OverlayReticle?) {
    if (reticle == null) {
        val c = center
        val arm = 10.dp.toPx()
        val faint = MistarColors.Paper.copy(alpha = 0.5f)
        drawLine(faint, Offset(c.x - arm, c.y), Offset(c.x + arm, c.y), 2.dp.toPx())
        drawLine(faint, Offset(c.x, c.y - arm), Offset(c.x, c.y + arm), 2.dp.toPx())
        return
    }
    val at = reticle.at.offset
    val radius = 26.dp.toPx()
    val color = when (reticle.kind) {
        ReticleKind.ON_VERTICAL_GUIDE -> MistarColors.Aqua
        else -> MistarColors.Paper
    }
    if (reticle.snapsToClose) {
        drawCircle(MistarColors.Volt.copy(alpha = 0.35f), radius, at)
    }
    drawCircle(Color.Black.copy(alpha = 0.25f), radius, at, style = Stroke(5.dp.toPx()))
    drawCircle(
        color = color,
        radius = radius,
        center = at,
        style = Stroke(
            width = 2.dp.toPx(),
            pathEffect = if (reticle.kind == ReticleKind.ON_SURFACE) {
                PathEffect.dashPathEffect(floatArrayOf(5.dp.toPx(), 5.dp.toPx()))
            } else {
                null
            },
        ),
    )
    val tick = 7.dp.toPx()
    listOf(Offset(1f, 0f), Offset(-1f, 0f), Offset(0f, 1f), Offset(0f, -1f)).forEach { d ->
        drawLine(color, at + d * (radius - tick / 2), at + d * (radius + tick / 2), 2.dp.toPx(), StrokeCap.Round)
    }
    drawCircle(MistarColors.Volt, 3.dp.toPx(), at)
}
