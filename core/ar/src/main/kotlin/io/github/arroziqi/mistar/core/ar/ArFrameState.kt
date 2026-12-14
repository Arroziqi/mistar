package io.github.arroziqi.mistar.core.ar

import io.github.arroziqi.mistar.core.measure.geometry.ScreenPoint
import io.github.arroziqi.mistar.core.measure.geometry.SurfaceLevel
import io.github.arroziqi.mistar.core.measure.model.Vec3

/**
 * Everything the UI needs from one AR frame, already projected to screen pixels.
 *
 * Published once per camera frame. It is plain data with no ARCore types, so everything above
 * `:core:ar` can be written and tested without ARCore. Pins and lines are not here: the engine
 * draws them itself, in sync with the camera image.
 */
data class ArFrameState(
    val tracking: TrackingStatus = TrackingStatus.Initializing,
    val surface: SurfaceStatus = SurfaceStatus.Searching(0f),
    val reticle: Reticle? = null,
    val viewport: Viewport = Viewport(0, 0),
    /** Increments every time a tracker reset is detected; pins from before it are unreliable. */
    val trackerResets: Int = 0,
)

sealed interface TrackingStatus {
    data object Initializing : TrackingStatus
    data object Tracking : TrackingStatus
    data class Limited(val reason: LimitReason) : TrackingStatus
    data object CameraUnavailable : TrackingStatus
}

enum class LimitReason { EXCESSIVE_MOTION, INSUFFICIENT_LIGHT, INSUFFICIENT_FEATURES, OTHER }

sealed interface SurfaceStatus {
    data class Searching(val progress: Float) : SurfaceStatus
    data class Ready(val level: SurfaceLevel) : SurfaceStatus
}

/** Where a pin would land if the user tapped now. */
data class Reticle(val world: Vec3, val screen: ScreenPoint, val kind: ReticleKind)

enum class ReticleKind {
    /** On a plane ARCore detected: the most accurate case. */
    ON_DETECTED_PLANE,

    /** On the locked surface level, extrapolated beyond what ARCore has mapped. */
    ON_SURFACE,

    /** On the vertical pole above a height measurement's base pin. */
    ON_VERTICAL_GUIDE,
}

data class Viewport(val width: Int, val height: Int)
