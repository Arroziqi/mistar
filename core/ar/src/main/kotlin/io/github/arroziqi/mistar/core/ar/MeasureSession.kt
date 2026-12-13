package io.github.arroziqi.mistar.core.ar

import io.github.arroziqi.mistar.core.measure.model.Vec3
import kotlinx.coroutines.flow.StateFlow

/**
 * The measuring loop as seen from a ViewModel: a stream of frames in, a handful of commands out.
 *
 * Commands are queued and applied on the render thread at the start of the next frame, because
 * ARCore objects (anchors, the session) must only be touched there.
 */
interface MeasureSession {
    val frames: StateFlow<ArFrameState>

    fun setConstraint(constraint: ReticleConstraint)

    /** Anchors a pin at [position]; its refined position is reported in [ArFrameState.pins]. */
    fun addPin(id: Long, position: Vec3)

    fun removePin(id: Long)

    fun clearPins()

    /** Forgets the surface level so it is detected again, e.g. after moving to another table. */
    fun resetSurface()
}
