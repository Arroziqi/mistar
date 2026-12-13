package io.github.arroziqi.mistar.core.measure.history

import kotlinx.coroutines.flow.Flow

/** Saved measurements, newest first. Implemented in `:core:data`. */
interface MeasurementRepository {
    val measurements: Flow<List<SavedMeasurement>>

    suspend fun save(measurement: SavedMeasurement)

    suspend fun rename(id: String, name: String)

    suspend fun delete(id: String)
}
