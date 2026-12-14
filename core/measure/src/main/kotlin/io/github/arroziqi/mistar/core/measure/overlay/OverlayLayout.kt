package io.github.arroziqi.mistar.core.measure.overlay

import io.github.arroziqi.mistar.core.measure.draft.Draft
import io.github.arroziqi.mistar.core.measure.draft.Readout
import io.github.arroziqi.mistar.core.measure.geometry.ScreenPoint
import io.github.arroziqi.mistar.core.measure.model.MeasureMode
import io.github.arroziqi.mistar.core.measure.model.Vec3
import io.github.arroziqi.mistar.core.measure.units.MeasureFormatter

/**
 * What to draw over the camera for one frame, in screen pixels.
 *
 * Built on the render thread from the draft and the aiming point of the *same* camera frame, so
 * pins stay glued to the scene while the phone moves (see ADR 0005).
 */
data class OverlayLayout(
    val pins: List<OverlayPin>,
    val segments: List<OverlaySegment>,
    /** Corners of the area being measured, live corner included; empty unless there are three. */
    val fill: List<ScreenPoint>,
    /** The next tap closes the outline: the lens sits on the first corner. */
    val snapsToClose: Boolean,
) {
    companion object {
        val Empty = OverlayLayout(emptyList(), emptyList(), emptyList(), false)

        /**
         * @param aim where a pin would land now, or null when there is no target.
         * @param project world point to screen pixels; null for points behind the camera.
         */
        fun build(
            draft: Draft,
            aim: Vec3?,
            formatter: MeasureFormatter,
            project: (Vec3) -> ScreenPoint?,
        ): OverlayLayout {
            if (draft.isEmpty) return Empty.copy(snapsToClose = false)
            val snaps = aim != null && draft.wouldClose(aim)
            val liveAim = aim?.takeIf { draft.acceptsPins && !snaps }
            val readout = Readout.of(if (liveAim != null) draft.preview(liveAim) else draft)
            val placed = draft.pins.map { project(it.position) }
            val liveEnd = liveAim?.let(project)

            fun label(index: Int) = readout.segments.getOrNull(index)?.let(formatter::length).orEmpty()

            val segments = buildList {
                placed.zipWithNext().forEachIndexed { i, (a, b) ->
                    if (a != null && b != null) add(OverlaySegment(a, b, label(i), live = false))
                }
                if (draft.closed && placed.size >= Draft.MIN_AREA_PINS) {
                    val a = placed.last()
                    val b = placed.first()
                    if (a != null && b != null) add(OverlaySegment(a, b, label(readout.segments.lastIndex), live = false))
                }
                val last = placed.last()
                if (liveEnd != null && last != null) {
                    add(OverlaySegment(last, liveEnd, label(placed.size - 1), live = true))
                }
            }

            val fill = if (draft.mode == MeasureMode.AREA && placed.all { it != null }) {
                (placed.filterNotNull() + listOfNotNull(liveEnd)).takeIf { it.size >= Draft.MIN_AREA_PINS }.orEmpty()
            } else {
                emptyList()
            }

            return OverlayLayout(
                pins = placed.mapIndexedNotNull { i, at -> at?.let { OverlayPin(it, highlighted = i == 0 && snaps) } },
                segments = segments,
                fill = fill,
                snapsToClose = snaps,
            )
        }
    }
}

data class OverlayPin(val at: ScreenPoint, val highlighted: Boolean)

data class OverlaySegment(val start: ScreenPoint, val end: ScreenPoint, val label: String, val live: Boolean)
