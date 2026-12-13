package io.github.arroziqi.mistar.core.measure.geometry

import io.github.arroziqi.mistar.core.measure.model.Vec3

/**
 * Spots tracker resets.
 *
 * When ARCore loses its map and re-localises, the camera pose can leap by metres between two frames
 * while the phone is held still. Pins and the surface level from before the leap then live in a
 * different world from the room. A hand never moves that fast, so a step larger than
 * [maxStepMeters] (plus [lostFrameAllowanceMeters] for each frame tracking was lost, during which
 * the user may genuinely have walked) is treated as a reset.
 */
class TrackingGuard(
    private val maxStepMeters: Float = 0.30f,
    private val lostFrameAllowanceMeters: Float = 0.06f,
) {
    private var last: Vec3? = null
    private var lostFrames = 0

    /** Feeds one frame; returns true when [cameraPosition] is a jump from the last tracked frame. */
    fun onFrame(tracking: Boolean, cameraPosition: Vec3): Boolean {
        if (!tracking) {
            if (last != null) lostFrames += 1
            return false
        }
        val previous = last
        val jumped = previous != null &&
            previous.distanceTo(cameraPosition) > maxStepMeters + lostFrameAllowanceMeters * lostFrames
        last = cameraPosition
        lostFrames = 0
        return jumped
    }

    fun reset() {
        last = null
        lostFrames = 0
    }
}
