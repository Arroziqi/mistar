package io.github.arroziqi.mistar.core.measure.draft

import io.github.arroziqi.mistar.core.measure.geometry.PolygonMath
import io.github.arroziqi.mistar.core.measure.model.MeasureMode
import kotlin.math.abs

/**
 * The numbers a draft produces, in metres and square metres.
 *
 * @property segments length of every straight run, in placing order (the closing run last).
 * @property totalLength sum of [segments].
 * @property area polygon area; for an open area draft with three or more pins it is the area the
 * outline would enclose if closed now, so the readout can grow live while aiming.
 * @property height vertical distance between the two pins of a height draft.
 */
data class Readout(
    val segments: List<Float>,
    val totalLength: Float,
    val area: Float?,
    val height: Float?,
) {
    companion object {
        val Empty = Readout(emptyList(), 0f, null, null)

        fun of(draft: Draft): Readout {
            val points = draft.pins.map { it.position }
            if (points.size < 2) return Empty
            return when (draft.mode) {
                MeasureMode.DISTANCE -> {
                    val runs = points.zipWithNext { a, b -> a.distanceTo(b) }
                    Readout(runs, runs.sum(), area = null, height = null)
                }

                MeasureMode.AREA -> {
                    val runs = points.zipWithNext { a, b -> a.distanceTo(b) } +
                        if (draft.closed) listOf(points.last().distanceTo(points.first())) else emptyList()
                    val area = if (points.size >= Draft.MIN_AREA_PINS) PolygonMath.area(points) else null
                    Readout(runs, runs.sum(), area, height = null)
                }

                MeasureMode.HEIGHT -> {
                    val height = abs(points[1].y - points[0].y)
                    Readout(listOf(height), height, area = null, height = height)
                }
            }
        }
    }
}
