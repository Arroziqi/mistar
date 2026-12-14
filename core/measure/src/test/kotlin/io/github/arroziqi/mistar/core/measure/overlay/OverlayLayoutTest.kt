package io.github.arroziqi.mistar.core.measure.overlay

import io.github.arroziqi.mistar.core.measure.draft.Draft
import io.github.arroziqi.mistar.core.measure.draft.Placement
import io.github.arroziqi.mistar.core.measure.geometry.ScreenPoint
import io.github.arroziqi.mistar.core.measure.model.MeasureMode
import io.github.arroziqi.mistar.core.measure.model.Vec3
import io.github.arroziqi.mistar.core.measure.units.LengthUnit
import io.github.arroziqi.mistar.core.measure.units.MeasureFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayLayoutTest {

    private val cm = MeasureFormatter(LengthUnit.CENTIMETER)

    /** A top-down "camera": x and z in metres become pixels, 100 px per metre. */
    private val topDown: (Vec3) -> ScreenPoint? = { ScreenPoint(it.x * 100f, it.z * 100f) }

    private fun Draft.add(vararg points: Vec3): Draft = points.foldIndexed(this) { i, d, p ->
        (d.place(p, i.toLong()) as Placement.Added).draft
    }

    @Test
    fun `the live segment runs from the last pin to the aim and is labelled with its length`() {
        val draft = Draft(MeasureMode.DISTANCE).add(Vec3(0f, 0f, 0f))
        val layout = OverlayLayout.build(draft, Vec3(0.5f, 0f, 0f), cm, topDown)

        val live = layout.segments.single()
        assertTrue(live.live)
        assertEquals("50.0 cm", live.label)
        assertEquals(ScreenPoint(50f, 0f), live.end)
    }

    @Test
    fun `aiming at the first corner highlights it instead of drawing a live edge`() {
        val draft = Draft(MeasureMode.AREA).add(Vec3(0f, 0f, 0f), Vec3(1f, 0f, 0f), Vec3(1f, 0f, 1f))
        val layout = OverlayLayout.build(draft, Vec3(0.02f, 0f, 0.02f), cm, topDown)

        assertTrue(layout.snapsToClose)
        assertTrue(layout.pins.first().highlighted)
        assertTrue(layout.segments.none { it.live })
    }

    @Test
    fun `a closed area draws every edge, including the closing one, and fills`() {
        val draft = Draft(MeasureMode.AREA)
            .add(Vec3(0f, 0f, 0f), Vec3(2f, 0f, 0f), Vec3(2f, 0f, 1f), Vec3(0f, 0f, 1f))
            .close()
        val layout = OverlayLayout.build(draft, aim = null, cm, topDown)

        assertEquals(listOf("200.0 cm", "100.0 cm", "200.0 cm", "100.0 cm"), layout.segments.map { it.label })
        assertEquals(4, layout.fill.size)
    }

    @Test
    fun `pins behind the camera are skipped along with their segments`() {
        val draft = Draft(MeasureMode.DISTANCE).add(Vec3(0f, 0f, 0f), Vec3(1f, 0f, 0f))
        val behindOrigin: (Vec3) -> ScreenPoint? = { if (it.x == 0f) null else ScreenPoint(it.x, it.z) }
        val layout = OverlayLayout.build(draft, aim = null, cm, behindOrigin)

        assertEquals(1, layout.pins.size)
        assertTrue(layout.segments.isEmpty())
        assertFalse(layout.snapsToClose)
    }
}
