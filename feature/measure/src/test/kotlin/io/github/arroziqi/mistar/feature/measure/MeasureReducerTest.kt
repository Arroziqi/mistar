package io.github.arroziqi.mistar.feature.measure

import io.github.arroziqi.mistar.core.ar.ArFrameState
import io.github.arroziqi.mistar.core.ar.PinProjection
import io.github.arroziqi.mistar.core.ar.Reticle
import io.github.arroziqi.mistar.core.ar.ReticleConstraint
import io.github.arroziqi.mistar.core.ar.ReticleKind
import io.github.arroziqi.mistar.core.ar.SurfaceStatus
import io.github.arroziqi.mistar.core.ar.TrackingStatus
import io.github.arroziqi.mistar.core.measure.draft.Draft
import io.github.arroziqi.mistar.core.measure.draft.Placement
import io.github.arroziqi.mistar.core.measure.geometry.ScreenPoint
import io.github.arroziqi.mistar.core.measure.geometry.SurfaceLevel
import io.github.arroziqi.mistar.core.measure.geometry.SurfaceSource
import io.github.arroziqi.mistar.core.measure.model.MeasureMode
import io.github.arroziqi.mistar.core.measure.model.Vec3
import io.github.arroziqi.mistar.core.measure.units.LengthUnit
import io.github.arroziqi.mistar.core.measure.units.MeasureFormatter
import io.github.arroziqi.mistar.feature.measure.MeasureUiState.Hint
import io.github.arroziqi.mistar.feature.measure.MeasureUiState.Status
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasureReducerTest {

    private val cm = MeasureFormatter(LengthUnit.CENTIMETER)
    private val surface = SurfaceStatus.Ready(SurfaceLevel(0f, SurfaceSource.DETECTED_PLANE))

    private fun Draft.add(vararg points: Vec3): Draft = points.foldIndexed(this) { i, d, p ->
        (d.place(p, i.toLong()) as Placement.Added).draft
    }

    private fun frame(draft: Draft, aim: Vec3?) = ArFrameState(
        tracking = TrackingStatus.Tracking,
        surface = surface,
        reticle = aim?.let { Reticle(it, ScreenPoint(500f, 900f), ReticleKind.ON_DETECTED_PLANE) },
        pins = draft.pins.map { PinProjection(it.id, it.position, ScreenPoint(it.id * 100f, 100f)) },
    )

    @Test
    fun `live readout follows the lens before the second pin is placed`() {
        val draft = Draft(MeasureMode.DISTANCE).add(Vec3(0f, 0f, 0f))
        val state = MeasureReducer.reduce(frame(draft, aim = Vec3(0.5f, 0f, 0f)), draft, cm)

        assertEquals("50.0 cm", state.headline)
        assertEquals(Hint.DISTANCE_NEXT, state.hint)
        assertTrue(state.canPlace)
        assertFalse(state.canSave)
        assertTrue(state.overlay.segments.single().live)
    }

    @Test
    fun `aiming at the first corner offers to close the shape`() {
        val draft = Draft(MeasureMode.AREA).add(Vec3(0f, 0f, 0f), Vec3(1f, 0f, 0f), Vec3(1f, 0f, 1f))
        val state = MeasureReducer.reduce(frame(draft, aim = Vec3(0.02f, 0f, 0.02f)), draft, cm)

        assertEquals(Hint.AREA_CLOSE, state.hint)
        assertTrue(state.overlay.reticle!!.snapsToClose)
        assertTrue(state.overlay.pins.first().highlighted)
    }

    @Test
    fun `closed area shows square metres and its perimeter`() {
        val draft = Draft(MeasureMode.AREA).add(Vec3(0f, 0f, 0f), Vec3(2f, 0f, 0f), Vec3(2f, 0f, 1f), Vec3(0f, 0f, 1f)).close()
        val state = MeasureReducer.reduce(frame(draft, aim = null), draft, cm)

        assertEquals("2.00 m²", state.headline)
        assertEquals("600.0 cm", state.details.first { it.label == MeasureUiState.ReadoutLabel.PERIMETER }.value)
        assertTrue(state.canSave)
        assertEquals(4, state.overlay.segments.size)
    }

    @Test
    fun `no tracking means no reticle and an honest status`() {
        val draft = Draft(MeasureMode.DISTANCE)
        val state = MeasureReducer.reduce(ArFrameState(tracking = TrackingStatus.Initializing), draft, cm)

        assertEquals(Status.STARTING, state.status)
        assertNull(state.overlay.reticle)
        assertFalse(state.canPlace)
    }

    @Test
    fun `an estimated surface is flagged`() {
        val draft = Draft(MeasureMode.DISTANCE)
        val f = frame(draft, aim = Vec3(0f, 0f, -1f))
            .copy(surface = SurfaceStatus.Ready(SurfaceLevel(-1.3f, SurfaceSource.ESTIMATED)))
        assertEquals(Status.ESTIMATED_SURFACE, MeasureReducer.reduce(f, draft, cm).status)
    }

    @Test
    fun `constraints follow the draft`() {
        assertEquals(ReticleConstraint.Free, MeasureReducer.constraintFor(Draft(MeasureMode.AREA)))
        val base = Vec3(1f, 0.2f, 1f)
        assertEquals(ReticleConstraint.VerticalLine(base), MeasureReducer.constraintFor(Draft(MeasureMode.HEIGHT).add(base)))
        assertEquals(ReticleConstraint.HorizontalPlane(0.2f), MeasureReducer.constraintFor(Draft(MeasureMode.AREA).add(base)))
    }
}
