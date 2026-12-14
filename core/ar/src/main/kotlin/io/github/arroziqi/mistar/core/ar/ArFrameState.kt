package io.github.arroziqi.mistar.core.ar

import io.github.arroziqi.mistar.core.measure.geometry.ScreenPoint
import io.github.arroziqi.mistar.core.measure.model.Vec3

/**
 * Everything the UI needs from one AR frame, already projected to screen pixels.
 *
 * Published once per camera frame. It is plain data with no ARCore types, so everything above
 * `:core:ar` can be written and tested without ARCore. Pins and lines are not drawn from here: the
 * engine draws them itself, in sync with the camera image.
 */
data class ArFrameState(
    val tracking: TrackingStatus = TrackingStatus.Initializing,
    val surface: SurfaceStatus = SurfaceStatus.Searching,
    val reticle: Reticle? = null,
    val viewport: Viewport = Viewport(0, 0),
    /** Increments every time a tracker reset is detected; pins from before it are unreliable. */
    val trackerResets: Int = 0,
    /**
     * Where each pin's ARCore anchor is now, by pin id. ARCore moves anchors as it corrects its map;
     * the measurement should follow, or its numbers describe a map that no longer exists.
     */
    val pinPositions: Map<Long, Vec3> = emptyMap(),
)

sealed interface TrackingStatus {
    data object Initializing : TrackingStatus
    data object Tracking : TrackingStatus
    data class Limited(val reason: LimitReason) : TrackingStatus
    data object CameraUnavailable : TrackingStatus
}

enum class LimitReason { EXCESSIVE_MOTION, INSUFFICIENT_LIGHT, INSUFFICIENT_FEATURES, OTHER }

sealed interface SurfaceStatus {
    /** No surface has been found under the lens yet. */
    data object Searching : SurfaceStatus

    /** A detected plane has been aimed at; pins can be placed. */
    data object Ready : SurfaceStatus
}

/** Where a pin would land if the user tapped now. */
data class Reticle(val world: Vec3, val screen: ScreenPoint, val kind: ReticleKind)

enum class ReticleKind {
    /** On a plane ARCore detected: the most accurate case. */
    ON_DETECTED_PLANE,

    /** On a feature point, or on the last plane aimed at, past its mapped edge. */
    ON_SURFACE,

    /** On the vertical pole above a height measurement's base pin. */
    ON_VERTICAL_GUIDE,
}

data class Viewport(val width: Int, val height: Int)
