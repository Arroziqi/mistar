package io.github.arroziqi.mistar.core.measure.draft

/**
 * Tolerances for placing pins.
 *
 * @property minPinSpacingMeters two pins closer than this are a double tap, not two points.
 * @property closeSnapMeters an area pin landing this close to the first pin closes the outline.
 * @property closeSnapEdgeFraction the snap radius never exceeds this share of the shortest edge,
 * so small shapes do not close one corner early.
 */
data class DraftRules(
    val minPinSpacingMeters: Float = 0.01f,
    val closeSnapMeters: Float = 0.20f,
    val closeSnapEdgeFraction: Float = 0.35f,
)
