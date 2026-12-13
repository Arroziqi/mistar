package io.github.arroziqi.mistar.core.measure.geometry

import io.github.arroziqi.mistar.core.measure.model.Vec3

object PolygonMath {

    /**
     * Area of a planar polygon in 3D, by Newell's method.
     *
     * Newell sums the cross products of consecutive vertices; half the length of that vector is the
     * area, whatever way the polygon's plane faces. Using it instead of a top-down shoelace means a
     * shape traced on a slightly tilted surface (a ramp, a desk ARCore sees a few degrees off) is
     * not under-reported, and vertical outlines would work unchanged.
     */
    fun area(points: List<Vec3>): Float {
        if (points.size < 3) return 0f
        var sum = Vec3.Zero
        for (index in points.indices) {
            sum += points[index] cross points[(index + 1) % points.size]
        }
        return sum.length / 2f
    }

    fun perimeter(points: List<Vec3>, closed: Boolean): Float {
        if (points.size < 2) return 0f
        val open = points.zipWithNext { a, b -> a.distanceTo(b) }.sum()
        return if (closed) open + points.last().distanceTo(points.first()) else open
    }
}
