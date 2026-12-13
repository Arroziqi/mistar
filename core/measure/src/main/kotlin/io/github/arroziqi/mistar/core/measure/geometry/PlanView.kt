package io.github.arroziqi.mistar.core.measure.geometry

import io.github.arroziqi.mistar.core.measure.model.MeasureMode
import io.github.arroziqi.mistar.core.measure.model.Vec3

/** A 2D point in `0..1` on both axes, for drawing a saved shape in any box. */
data class PlanPoint(val u: Float, val v: Float)

/**
 * Flattens a measurement into a drawing: from above for distance and area, from the side for
 * height. The result is centred and scaled uniformly so shapes keep their proportions.
 */
object PlanView {

    fun of(mode: MeasureMode, points: List<Vec3>): List<PlanPoint> {
        if (points.isEmpty()) return emptyList()
        val flat = when (mode) {
            MeasureMode.HEIGHT -> points.map { (it.x - points[0].x + it.z - points[0].z) to -it.y }
            else -> points.map { it.x to it.z }
        }
        val minU = flat.minOf { it.first }
        val maxU = flat.maxOf { it.first }
        val minV = flat.minOf { it.second }
        val maxV = flat.maxOf { it.second }
        val span = maxOf(maxU - minU, maxV - minV)
        if (span == 0f) return flat.map { PlanPoint(0.5f, 0.5f) }
        val offsetU = (span - (maxU - minU)) / 2f
        val offsetV = (span - (maxV - minV)) / 2f
        return flat.map { (u, v) ->
            PlanPoint((u - minU + offsetU) / span, (v - minV + offsetV) / span)
        }
    }
}
