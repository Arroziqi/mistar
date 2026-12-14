package io.github.arroziqi.mistar.core.ar

import io.github.arroziqi.mistar.core.measure.draft.Draft
import io.github.arroziqi.mistar.core.measure.units.MeasureFormatter
import kotlinx.coroutines.flow.StateFlow

/**
 * The measuring loop as seen from a ViewModel: a stream of frames out, the current draft in.
 *
 * The engine draws the draft itself, on the render thread and with each frame's own camera
 * matrices, so pins never lag behind the camera image.
 */
interface MeasureSession {
    val frames: StateFlow<ArFrameState>

    /** What is being measured and how to label it. Drawn from the next frame on. */
    fun setScene(draft: Draft, formatter: MeasureFormatter)

    fun setConstraint(constraint: ReticleConstraint)

    /** Forgets the surface level so it is detected again, e.g. after moving to another table. */
    fun resetSurface()
}
