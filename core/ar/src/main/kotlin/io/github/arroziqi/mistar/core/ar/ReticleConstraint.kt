package io.github.arroziqi.mistar.core.ar

import io.github.arroziqi.mistar.core.measure.model.Vec3

/**
 * How the aiming point is solved this frame. Chosen by the caller from the measurement in progress;
 * the engine itself knows nothing about measuring modes.
 */
sealed interface ReticleConstraint {
    /** Whatever is under the lens: a detected plane, a feature point, or the last plane extended. */
    data object Free : ReticleConstraint

    /** Stay on the horizontal plane at [y], so every corner of an area lies in one plane. */
    data class HorizontalPlane(val y: Float) : ReticleConstraint

    /** Slide along the vertical line through [base], for height. */
    data class VerticalLine(val base: Vec3) : ReticleConstraint
}
