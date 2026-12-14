package io.github.arroziqi.mistar.core.measure.geometry

/** Where the current surface height came from, most trustworthy first. */
enum class SurfaceSource {
    /** A horizontal plane ARCore detected under the reticle. */
    DETECTED_PLANE,

    /** Several feature points under the reticle that agree on one height. */
    FEATURE_POINTS,

    /** No surface found in time; assumed from how high a phone is usually held. */
    ESTIMATED,
}

data class SurfaceLevel(val y: Float, val source: SurfaceSource)

/**
 * Keeps track of the height of the surface being measured on.
 *
 * ARCore plane detection is excellent on textured surfaces and slow or absent on plain, glossy or
 * dark ones. Measuring should not stall on that, so once *a* height is known the surface is treated
 * as an infinite plane at that height and the aiming ray is intersected with it (see
 * [Ray.intersectHorizontalPlane]). Points far away, in shadow or under furniture become reachable.
 *
 * The height comes from three sources:
 * 1. **Detected plane** — adopted immediately, and always replaces a weaker source. The surface
 *    follows what the user aims at, so moving from the floor to a table "just works".
 * 2. **Feature points** — adopted once [Config.requiredPoints] samples agree within
 *    [Config.pointToleranceMeters]; the median is used so a stray point cannot drag it.
 * 3. **Estimate** — after [Config.estimateAfterFrames] tracked frames with nothing better, the
 *    surface is assumed [Config.assumedCameraHeightMeters] below the phone. Clearly flagged in the
 *    UI, because it is a guess.
 *
 * Pure Kotlin, so every rule is unit tested.
 */
class SurfaceLock(private val config: Config = Config()) {

    data class Config(
        val minClearanceMeters: Float = 0.05f,
        val maxClearanceMeters: Float = 2.5f,
        val minPlaneAreaSqm: Float = 0.02f,
        val requiredPoints: Int = 6,
        val pointWindow: Int = 10,
        val pointToleranceMeters: Float = 0.03f,
        // About 20 s at 30 fps: plane detection on an ordinary table takes 5–15 s, and a pin placed on a
        // guessed level is wrong, so the guess must not win that race.
        val estimateAfterFrames: Int = 600,
        val assumedCameraHeightMeters: Float = 1.3f,
    )

    var level: SurfaceLevel? = null
        private set

    val isLocked: Boolean get() = level != null

    private val pointSamples = ArrayDeque<Float>()
    private var trackedFrames = 0

    /** `0..1` while searching, for the coach UI. */
    val searchProgress: Float
        get() = if (isLocked) 1f else (trackedFrames.toFloat() / config.estimateAfterFrames).coerceIn(0f, 0.99f)

    /**
     * Counts one tracked frame with the camera at [cameraY]. Returns true when this frame made the
     * lock fall back to [SurfaceSource.ESTIMATED].
     */
    fun onTrackedFrame(cameraY: Float): Boolean {
        if (isLocked) return false
        trackedFrames += 1
        if (trackedFrames < config.estimateAfterFrames) return false
        level = SurfaceLevel(cameraY - config.assumedCameraHeightMeters, SurfaceSource.ESTIMATED)
        return true
    }

    /** A horizontal plane under the reticle. Returns true when the level changed. */
    fun offerPlane(planeY: Float, cameraY: Float, areaSqm: Float): Boolean {
        if (!isPlausible(planeY, cameraY) || areaSqm < config.minPlaneAreaSqm) return false
        val next = SurfaceLevel(planeY, SurfaceSource.DETECTED_PLANE)
        if (level == next) return false
        level = next
        pointSamples.clear()
        return true
    }

    /** A feature point under the reticle. Returns true when it locked the level. */
    fun offerPoint(pointY: Float, cameraY: Float): Boolean {
        val current = level
        if (current != null && current.source != SurfaceSource.ESTIMATED) return false
        if (!isPlausible(pointY, cameraY)) return false

        pointSamples.addLast(pointY)
        while (pointSamples.size > config.pointWindow) pointSamples.removeFirst()
        if (pointSamples.size < config.requiredPoints) return false

        val sorted = pointSamples.sorted()
        val median = sorted[sorted.size / 2]
        val agreeing = sorted.count { kotlin.math.abs(it - median) <= config.pointToleranceMeters }
        if (agreeing < config.requiredPoints) return false

        level = SurfaceLevel(median, SurfaceSource.FEATURE_POINTS)
        pointSamples.clear()
        return true
    }

    /** Forgets the level, e.g. after the tracker reset the world. Search progress is kept. */
    fun release() {
        level = null
        pointSamples.clear()
    }

    fun reset() {
        release()
        trackedFrames = 0
    }

    private fun isPlausible(y: Float, cameraY: Float): Boolean =
        (cameraY - y) in config.minClearanceMeters..config.maxClearanceMeters
}
