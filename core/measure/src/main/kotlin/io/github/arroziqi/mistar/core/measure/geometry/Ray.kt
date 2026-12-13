package io.github.arroziqi.mistar.core.measure.geometry

import io.github.arroziqi.mistar.core.measure.model.Vec3
import kotlin.math.abs

/** A half-line from [origin] along [direction], which is kept unit length. */
class Ray(val origin: Vec3, direction: Vec3) {

    val direction: Vec3 = direction.normalized()

    fun pointAt(distance: Float): Vec3 = origin + direction * distance

    /**
     * Where the ray meets the horizontal plane at height [planeY], or null when it never does.
     *
     * Rays that run almost parallel to the plane are refused: at a grazing angle a pixel of aim is
     * metres on the surface, so the "hit" would be noise rather than a measurement.
     */
    fun intersectHorizontalPlane(planeY: Float, minSlope: Float = MIN_SLOPE): Vec3? {
        val dy = direction.y
        if (abs(dy) < minSlope) return null
        val distance = (planeY - origin.y) / dy
        if (distance <= 0f || !distance.isFinite()) return null
        return pointAt(distance)
    }

    /**
     * The point on the vertical line through [base] that the ray passes closest to.
     *
     * This is how height is measured: after the base pin, the user aims at the top of the object
     * and the target slides up and down an invisible pole standing on the base. Two skew lines
     * have one pair of closest points; the one on the pole is the answer. Null when the ray looks
     * straight up or down along the pole (no unique closest point) or the point is behind the camera.
     */
    fun closestPointOnVerticalLine(base: Vec3): Vec3? {
        val up = Vec3.Up
        val w0 = origin - base
        val b = direction dot up
        val d = direction dot w0
        val e = up dot w0
        // |direction| = |up| = 1, so a = c = 1 in the textbook formula.
        val denominator = 1f - b * b
        if (denominator < PARALLEL_EPSILON) return null
        val alongRay = (b * e - d) / denominator
        if (alongRay <= 0f) return null
        val alongPole = (e - b * d) / denominator
        return Vec3(base.x, base.y + alongPole, base.z)
    }

    companion object {
        const val MIN_SLOPE = 0.02f
        private const val PARALLEL_EPSILON = 1e-4f
    }
}
