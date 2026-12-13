package io.github.arroziqi.mistar.core.data

import io.github.arroziqi.mistar.core.measure.history.SavedMeasurement
import io.github.arroziqi.mistar.core.measure.model.MeasureMode
import io.github.arroziqi.mistar.core.measure.model.Vec3
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class FileMeasurementRepositoryTest {

    @get:Rule
    val folder = TemporaryFolder()

    private fun measurement(id: String, createdAt: Long) = SavedMeasurement(
        id = id,
        name = "Desk $id",
        mode = MeasureMode.AREA,
        points = listOf(Vec3(0f, 0f, 0f), Vec3(1f, 0f, 0f), Vec3(1f, 0f, 0.6f)),
        closed = true,
        createdAtEpochMillis = createdAt,
    )

    @Test
    fun `saved measurements survive a new repository instance, newest first`() = runTest {
        val file = folder.root.resolve("measurements.json")
        val dispatcher = StandardTestDispatcher(testScheduler)
        FileMeasurementRepository(file, dispatcher).apply {
            save(measurement("a", createdAt = 1))
            save(measurement("b", createdAt = 2))
        }

        val reloaded = FileMeasurementRepository(file, dispatcher).measurements.first()
        assertEquals(listOf("b", "a"), reloaded.map { it.id })
        assertEquals(measurement("a", 1), reloaded[1])
    }

    @Test
    fun `rename and delete`() = runTest {
        val repo = FileMeasurementRepository(folder.root.resolve("m.json"), StandardTestDispatcher(testScheduler))
        repo.save(measurement("a", 1))
        repo.rename("a", "Kitchen floor")
        assertEquals("Kitchen floor", repo.measurements.first().single().name)
        repo.delete("a")
        assertTrue(repo.measurements.first().isEmpty())
    }

    @Test
    fun `a corrupt file reads as empty instead of crashing`() = runTest {
        val file = folder.root.resolve("bad.json").apply { writeText("{ not json") }
        val repo = FileMeasurementRepository(file, StandardTestDispatcher(testScheduler))
        assertTrue(repo.measurements.first().isEmpty())
    }
}
