package io.github.arroziqi.mistar.core.data

import io.github.arroziqi.mistar.core.measure.history.SavedMeasurement
import io.github.arroziqi.mistar.core.measure.model.MeasureMode
import io.github.arroziqi.mistar.core.measure.model.Vec3
import kotlinx.serialization.Serializable

/**
 * On-disk shape of a [SavedMeasurement].
 *
 * Kept separate from the domain model so the file format can evolve (it carries [version]) without
 * the domain depending on a serialization library.
 */
@Serializable
internal data class MeasurementFileDto(
    val version: Int = CURRENT_VERSION,
    val measurements: List<MeasurementDto> = emptyList(),
) {
    companion object {
        const val CURRENT_VERSION = 1
    }
}

@Serializable
internal data class MeasurementDto(
    val id: String,
    val name: String,
    val mode: String,
    val points: List<PointDto>,
    val closed: Boolean,
    val createdAt: Long,
)

@Serializable
internal data class PointDto(val x: Float, val y: Float, val z: Float)

internal fun SavedMeasurement.toDto() = MeasurementDto(
    id = id,
    name = name,
    mode = mode.name,
    points = points.map { PointDto(it.x, it.y, it.z) },
    closed = closed,
    createdAt = createdAtEpochMillis,
)

/** Null for a record whose mode this version does not know, so one bad entry never loses the rest. */
internal fun MeasurementDto.toDomainOrNull(): SavedMeasurement? {
    val mode = MeasureMode.entries.firstOrNull { it.name == mode } ?: return null
    return SavedMeasurement(
        id = id,
        name = name,
        mode = mode,
        points = points.map { Vec3(it.x, it.y, it.z) },
        closed = closed,
        createdAtEpochMillis = createdAt,
    )
}
