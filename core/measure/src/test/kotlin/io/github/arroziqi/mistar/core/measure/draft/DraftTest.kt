package io.github.arroziqi.mistar.core.measure.draft

import io.github.arroziqi.mistar.core.measure.model.MeasureMode
import io.github.arroziqi.mistar.core.measure.model.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DraftTest {

    @Test
    fun `pins follow their refined anchor positions`() {
        val draft = Draft(MeasureMode.DISTANCE).add(0f, 0f).add(1f, 0f)
        val moved = draft.withPinPositions(mapOf(1L to Vec3(1.05f, 0f, 0f)))
        assertEquals(Vec3(0f, 0f, 0f), moved.pins[0].position)
        assertEquals(Vec3(1.05f, 0f, 0f), moved.pins[1].position)
        assertEquals(listOf(0L, 1L), moved.pins.map { it.id })
    }

    @Test
    fun `sub-millimetre anchor noise leaves the draft untouched`() {
        val draft = Draft(MeasureMode.DISTANCE).add(0f, 0f)
        assertTrue(draft.withPinPositions(mapOf(0L to Vec3(0.0004f, 0f, 0f))) === draft)
        assertTrue(draft.withPinPositions(mapOf(7L to Vec3(3f, 0f, 0f))) === draft)
    }

    private fun Draft.add(x: Float, z: Float, y: Float = 0f): Draft {
        val result = place(Vec3(x, y, z), id = pins.size.toLong())
        return when (result) {
            is Placement.Added -> result.draft
            is Placement.Closed -> result.draft
            is Placement.Rejected -> error("rejected: ${result.reason}")
        }
    }

    @Test
    fun `distance is complete with two pins and keeps accepting more`() {
        val draft = Draft(MeasureMode.DISTANCE).add(0f, 0f).add(1f, 0f)
        assertTrue(draft.isComplete)
        assertTrue(draft.acceptsPins)
    }

    @Test
    fun `a pin on top of the previous one is rejected`() {
        val draft = Draft(MeasureMode.DISTANCE).add(0f, 0f)
        val result = draft.place(Vec3(0.005f, 0f, 0f), id = 9)
        assertEquals(Placement.Rejected(RejectReason.TOO_CLOSE), result)
    }

    @Test
    fun `area closes when the last pin lands on the first`() {
        val draft = Draft(MeasureMode.AREA).add(0f, 0f).add(2f, 0f).add(2f, 2f).add(0f, 2f)
        val result = draft.place(Vec3(0.05f, 0f, 0.05f), id = 4)
        assertTrue(result is Placement.Closed)
        assertTrue((result as Placement.Closed).draft.isComplete)
    }

    @Test
    fun `a small square does not close one corner early`() {
        // 30 cm sides: the fourth corner sits 30 cm from the first. A fixed snap radius larger than
        // that would close the square as a triangle; the edge-relative radius (10.5 cm) does not.
        val draft = Draft(MeasureMode.AREA).add(0f, 0f).add(0.3f, 0f).add(0.3f, 0.3f)
        val result = draft.place(Vec3(0f, 0f, 0.3f), id = 3)
        assertTrue(result is Placement.Added)
    }

    @Test
    fun `height takes exactly two pins`() {
        val draft = Draft(MeasureMode.HEIGHT).add(0f, 0f).add(0f, 0f, y = 1.2f)
        assertTrue(draft.isComplete)
        assertFalse(draft.acceptsPins)
        assertEquals(Placement.Rejected(RejectReason.FULL), draft.place(Vec3(1f, 1f, 1f), id = 5))
    }

    @Test
    fun `undo reopens a closed area before removing pins`() {
        val closed = Draft(MeasureMode.AREA).add(0f, 0f).add(1f, 0f).add(1f, 1f).close()
        assertTrue(closed.closed)
        val reopened = closed.undo()
        assertFalse(reopened.closed)
        assertEquals(3, reopened.pins.size)
        assertEquals(2, reopened.undo().pins.size)
    }

    @Test
    fun `switching mode starts an empty draft`() {
        val draft = Draft(MeasureMode.DISTANCE).add(0f, 0f).switchedTo(MeasureMode.AREA)
        assertTrue(draft.isEmpty)
        assertEquals(MeasureMode.AREA, draft.mode)
    }
}
