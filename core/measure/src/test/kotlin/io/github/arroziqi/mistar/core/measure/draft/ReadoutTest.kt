package io.github.arroziqi.mistar.core.measure.draft

import io.github.arroziqi.mistar.core.measure.model.MeasureMode
import io.github.arroziqi.mistar.core.measure.model.Pin
import io.github.arroziqi.mistar.core.measure.model.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReadoutTest {

    private fun draft(mode: MeasureMode, closed: Boolean, vararg points: Vec3) =
        Draft(mode, points.mapIndexed { i, p -> Pin(i.toLong(), p) }, closed)

    @Test
    fun `distance sums every run`() {
        val readout = Readout.of(
            draft(MeasureMode.DISTANCE, false, Vec3(0f, 0f, 0f), Vec3(3f, 0f, 0f), Vec3(3f, 0f, 4f)),
        )
        assertEquals(listOf(3f, 4f), readout.segments)
        assertEquals(7f, readout.totalLength, 1e-5f)
        assertNull(readout.area)
    }

    @Test
    fun `closed rectangle reports area and perimeter`() {
        val readout = Readout.of(
            draft(
                MeasureMode.AREA, true,
                Vec3(0f, 0f, 0f), Vec3(4f, 0f, 0f), Vec3(4f, 0f, 2.5f), Vec3(0f, 0f, 2.5f),
            ),
        )
        assertEquals(10f, readout.area!!, 1e-4f)
        assertEquals(13f, readout.totalLength, 1e-4f)
        assertEquals(4, readout.segments.size)
    }

    @Test
    fun `area of a tilted square is not under-reported`() {
        // A 1 m square tilted 30 degrees: a top-down shoelace would give cos(30) = 0.866 m².
        val c = 0.8660254f
        val s = 0.5f
        val readout = Readout.of(
            draft(MeasureMode.AREA, true, Vec3(0f, 0f, 0f), Vec3(1f, 0f, 0f), Vec3(1f, s, c), Vec3(0f, s, c)),
        )
        assertEquals(1f, readout.area!!, 1e-4f)
    }

    @Test
    fun `height is the vertical difference only`() {
        val readout = Readout.of(draft(MeasureMode.HEIGHT, false, Vec3(0f, 0f, 0f), Vec3(0.02f, 1.5f, 0f)))
        assertEquals(1.5f, readout.height!!, 1e-5f)
    }
}
