package io.github.arroziqi.mistar.core.measure.history

import io.github.arroziqi.mistar.core.measure.draft.Draft
import io.github.arroziqi.mistar.core.measure.draft.Readout
import io.github.arroziqi.mistar.core.measure.model.MeasureMode
import io.github.arroziqi.mistar.core.measure.model.Pin
import io.github.arroziqi.mistar.core.measure.model.Vec3

/**
 * A finished measurement the user kept.
 *
 * Only the points are stored; every number is recomputed through [Readout], so a fix to the maths
 * also fixes old measurements and stored values can never disagree with the shape.
 */
data class SavedMeasurement(
    val id: String,
    val name: String,
    val mode: MeasureMode,
    val points: List<Vec3>,
    val closed: Boolean,
    val createdAtEpochMillis: Long,
) {
    val readout: Readout
        get() = Readout.of(Draft(mode, points.mapIndexed { index, p -> Pin(index.toLong(), p) }, closed))
}
