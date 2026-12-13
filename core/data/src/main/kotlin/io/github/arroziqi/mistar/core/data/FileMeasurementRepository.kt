package io.github.arroziqi.mistar.core.data

import io.github.arroziqi.mistar.core.measure.history.MeasurementRepository
import io.github.arroziqi.mistar.core.measure.history.SavedMeasurement
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Stores measurements as one small JSON file.
 *
 * A few hundred measurements are a few hundred kilobytes, so a database would be ceremony. Writes
 * go to a temporary file that is then renamed over the real one, so a crash mid-write can never
 * leave a half-written history behind.
 */
class FileMeasurementRepository(
    private val file: File,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
) : MeasurementRepository {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
    }
    private val mutex = Mutex()
    private val state = MutableStateFlow<List<SavedMeasurement>?>(null)

    /** Loads the file on first collection, then follows every change. */
    override val measurements: Flow<List<SavedMeasurement>> = flow {
        ensureLoaded()
        emitAll(state.filterNotNull())
    }

    override suspend fun save(measurement: SavedMeasurement) = update { list ->
        listOf(measurement) + list.filterNot { it.id == measurement.id }
    }

    override suspend fun rename(id: String, name: String) = update { list ->
        list.map { if (it.id == id) it.copy(name = name) else it }
    }

    override suspend fun delete(id: String) = update { list -> list.filterNot { it.id == id } }

    private suspend fun update(transform: (List<SavedMeasurement>) -> List<SavedMeasurement>) {
        mutex.withLock {
            val next = transform(loadLocked()).sortedByDescending { it.createdAtEpochMillis }
            write(next)
            state.value = next
        }
    }

    private suspend fun ensureLoaded() {
        if (state.value != null) return
        mutex.withLock { loadLocked() }
    }

    private suspend fun loadLocked(): List<SavedMeasurement> {
        state.value?.let { return it }
        val loaded = withContext(ioDispatcher) {
            if (!file.exists()) return@withContext emptyList()
            runCatching { json.decodeFromString<MeasurementFileDto>(file.readText()) }
                .getOrNull()
                ?.measurements
                ?.mapNotNull { it.toDomainOrNull() }
                ?.sortedByDescending { it.createdAtEpochMillis }
                .orEmpty()
        }
        state.value = loaded
        return loaded
    }

    private suspend fun write(list: List<SavedMeasurement>) = withContext(ioDispatcher) {
        file.parentFile?.mkdirs()
        val temp = File(file.parentFile, "${file.name}.tmp")
        temp.writeText(json.encodeToString(MeasurementFileDto(measurements = list.map { it.toDto() })))
        if (!temp.renameTo(file)) {
            temp.copyTo(file, overwrite = true)
            temp.delete()
        }
    }
}
