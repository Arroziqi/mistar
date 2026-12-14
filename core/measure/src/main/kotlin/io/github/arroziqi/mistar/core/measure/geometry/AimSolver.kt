package io.github.arroziqi.mistar.core.measure.geometry

import io.github.arroziqi.mistar.core.measure.model.Vec3

/** What ARCore found along the aiming ray, nearest first. Plain data, no ARCore types. */
data class SurfaceHit(val point: Vec3, val kind: Kind) {
    enum class Kind {
        /** Inside the polygon of a detected horizontal plane. */
        PLANE,

        /** A tracked feature point with an estimated surface normal. */
        FEATURE_POINT,
    }
}

/** Where the lens points this frame, and how it got there. */
data class Aim(val point: Vec3, val source: Source) {
    enum class Source {
        /** On a detected plane, under the lens: the most accurate case. */
        PLANE,

        /** On a feature point under the lens. */
        FEATURE_POINT,

        /** Past the edge of the plane aimed at last, on that plane's height. */
        EXTENDED_PLANE,
    }
}

/**
 * Turns the hits under the lens into the point a pin would be placed on.
 *
 * Everything starts from what ARCore actually found under the lens, never from one height assumed
 * for the whole scene. A desk with a laptop on it has several surfaces a few centimetres to tens of
 * centimetres apart; a single "surface level" jumps between them and drops pins at the wrong height,
 * where they float and slide as the phone moves.
 *
 * Order of trust:
 * 1. a detected plane under the lens;
 * 2. a feature point under the lens;
 * 3. the plane aimed at most recently, extended past its edge, so the lens does not vanish the moment
 *    it leaves the mapped patch. Only that plane: it is the surface the user is measuring on.
 *
 * Pure Kotlin, so every rule is unit tested.
 */
class AimSolver(private val config: Config = Config()) {

    data class Config(
        /** A surface closer to the lens than this is a misread; nobody measures that close. */
        val minDistanceMeters: Float = 0.08f,
        /** Past this, phone AR error is larger than most things worth measuring. */
        val maxDistanceMeters: Float = 8f,
    )

    /** Height of the plane aimed at most recently, or null before any plane was seen. */
    var lastPlaneY: Float? = null
        private set

    /** True once a real surface has been found under the lens. */
    val hasSurface: Boolean get() = lastPlaneY != null

    fun solve(ray: Ray, hits: List<SurfaceHit>): Aim? {
        val reachable = hits.filter { inReach(ray.origin, it.point) }

        reachable.firstOrNull { it.kind == SurfaceHit.Kind.PLANE }?.let { hit ->
            lastPlaneY = hit.point.y
            return Aim(hit.point, Aim.Source.PLANE)
        }
        reachable.firstOrNull { it.kind == SurfaceHit.Kind.FEATURE_POINT }?.let { hit ->
            return Aim(hit.point, Aim.Source.FEATURE_POINT)
        }
        val planeY = lastPlaneY ?: return null
        val extended = ray.intersectHorizontalPlane(planeY) ?: return null
        return if (inReach(ray.origin, extended)) Aim(extended, Aim.Source.EXTENDED_PLANE) else null
    }

    /** Forgets the remembered plane, e.g. after ARCore's world jumped or the user asked to rescan. */
    fun reset() {
        lastPlaneY = null
    }

    private fun inReach(camera: Vec3, point: Vec3): Boolean =
        camera.distanceTo(point) in config.minDistanceMeters..config.maxDistanceMeters
}
