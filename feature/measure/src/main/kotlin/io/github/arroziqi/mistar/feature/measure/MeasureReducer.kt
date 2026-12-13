package io.github.arroziqi.mistar.feature.measure

import io.github.arroziqi.mistar.core.ar.ArFrameState
import io.github.arroziqi.mistar.core.ar.LimitReason
import io.github.arroziqi.mistar.core.ar.ReticleConstraint
import io.github.arroziqi.mistar.core.ar.SurfaceStatus
import io.github.arroziqi.mistar.core.ar.TrackingStatus
import io.github.arroziqi.mistar.core.measure.draft.Draft
import io.github.arroziqi.mistar.core.measure.draft.Readout
import io.github.arroziqi.mistar.core.measure.geometry.ScreenPoint
import io.github.arroziqi.mistar.core.measure.geometry.SurfaceSource
import io.github.arroziqi.mistar.core.measure.model.MeasureMode
import io.github.arroziqi.mistar.core.measure.units.MeasureFormatter
import io.github.arroziqi.mistar.feature.measure.MeasureUiState.Hint
import io.github.arroziqi.mistar.feature.measure.MeasureUiState.OverlayPin
import io.github.arroziqi.mistar.feature.measure.MeasureUiState.OverlayReticle
import io.github.arroziqi.mistar.feature.measure.MeasureUiState.OverlaySegment
import io.github.arroziqi.mistar.feature.measure.MeasureUiState.ReadoutLabel
import io.github.arroziqi.mistar.feature.measure.MeasureUiState.ReadoutLine
import io.github.arroziqi.mistar.feature.measure.MeasureUiState.Status

/**
 * Pure mapping from (AR frame, draft, units) to [MeasureUiState].
 *
 * Kept outside the ViewModel so the whole screen logic is a plain function, unit tested with
 * hand-built frames.
 */
internal object MeasureReducer {

    /** How the engine should solve the aiming point for this draft. */
    fun constraintFor(draft: Draft): ReticleConstraint {
        val first = draft.pins.firstOrNull() ?: return ReticleConstraint.Free
        return when (draft.mode) {
            MeasureMode.HEIGHT -> if (draft.pins.size == 1) ReticleConstraint.VerticalLine(first.position)
            else ReticleConstraint.Free

            MeasureMode.AREA -> ReticleConstraint.HorizontalPlane(first.position.y)
            MeasureMode.DISTANCE -> ReticleConstraint.Free
        }
    }

    fun reduce(frame: ArFrameState, draft: Draft, formatter: MeasureFormatter): MeasureUiState {
        val status = statusOf(frame)
        val tracking = frame.tracking == TrackingStatus.Tracking
        val reticle = frame.reticle?.takeIf { tracking }
        val aiming = reticle != null && draft.acceptsPins
        val snapsToClose = reticle != null && draft.wouldClose(reticle.world)

        val shown = if (aiming && !snapsToClose) draft.preview(reticle!!.world) else draft
        val readout = Readout.of(shown)
        val screenOf = frame.pins.associate { it.id to it.screen }

        return MeasureUiState(
            mode = draft.mode,
            status = status,
            hint = hintOf(frame, draft, reticle != null, snapsToClose),
            headline = headlineOf(shown, readout, formatter),
            details = detailsOf(shown, readout, formatter),
            overlay = MeasureUiState.Overlay(
                pins = draft.pins.mapIndexedNotNull { index, pin ->
                    screenOf[pin.id]?.let { OverlayPin(it, highlighted = index == 0 && snapsToClose) }
                },
                segments = segmentsOf(draft, screenOf, reticle?.screen?.takeIf { aiming && !snapsToClose }, readout, formatter),
                fill = fillOf(draft, screenOf, reticle?.screen?.takeIf { aiming && !snapsToClose }),
                reticle = reticle?.let { OverlayReticle(it.screen, it.kind, snapsToClose) },
                guide = frame.guide,
            ),
            canPlace = aiming,
            canUndo = draft.canUndo,
            canClose = draft.canClose,
            canSave = draft.isComplete,
            showsCloseAction = draft.mode == MeasureMode.AREA && !draft.closed,
        )
    }

    private fun statusOf(frame: ArFrameState): Status = when (val tracking = frame.tracking) {
        TrackingStatus.Initializing -> Status.STARTING
        TrackingStatus.CameraUnavailable -> Status.CAMERA_UNAVAILABLE
        is TrackingStatus.Limited -> when (tracking.reason) {
            LimitReason.EXCESSIVE_MOTION -> Status.MOVING_TOO_FAST
            LimitReason.INSUFFICIENT_LIGHT -> Status.TOO_DARK
            LimitReason.INSUFFICIENT_FEATURES -> Status.LOW_DETAIL
            LimitReason.OTHER -> Status.LOST
        }

        TrackingStatus.Tracking -> when (val surface = frame.surface) {
            is SurfaceStatus.Searching -> Status.SEARCHING
            is SurfaceStatus.Ready ->
                if (surface.level.source == SurfaceSource.ESTIMATED) Status.ESTIMATED_SURFACE else Status.READY
        }
    }

    private fun hintOf(frame: ArFrameState, draft: Draft, hasReticle: Boolean, snapsToClose: Boolean): Hint {
        val searching = frame.surface is SurfaceStatus.Searching && draft.isEmpty
        return when {
            frame.tracking != TrackingStatus.Tracking || searching -> Hint.MOVE_PHONE
            !hasReticle && draft.acceptsPins -> Hint.AIM_AT_SURFACE
            else -> when (draft.mode) {
                MeasureMode.DISTANCE -> when (draft.pins.size) {
                    0 -> Hint.DISTANCE_START
                    1 -> Hint.DISTANCE_NEXT
                    else -> Hint.DISTANCE_DONE
                }

                MeasureMode.AREA -> when {
                    draft.closed -> Hint.AREA_DONE
                    snapsToClose -> Hint.AREA_CLOSE
                    draft.isEmpty -> Hint.AREA_START
                    else -> Hint.AREA_NEXT
                }

                MeasureMode.HEIGHT -> when (draft.pins.size) {
                    0 -> Hint.HEIGHT_BASE
                    1 -> Hint.HEIGHT_TOP
                    else -> Hint.HEIGHT_DONE
                }
            }
        }
    }

    private fun headlineOf(draft: Draft, readout: Readout, formatter: MeasureFormatter): String? = when (draft.mode) {
        MeasureMode.DISTANCE -> readout.totalLength.takeIf { draft.pins.size >= 2 }?.let(formatter::length)
        MeasureMode.AREA -> readout.area?.let(formatter::area)
        MeasureMode.HEIGHT -> readout.height?.let(formatter::length)
    }

    private fun detailsOf(draft: Draft, readout: Readout, formatter: MeasureFormatter): List<ReadoutLine> =
        when (draft.mode) {
            MeasureMode.DISTANCE -> if (readout.segments.size > 1) listOf(
                ReadoutLine(ReadoutLabel.SEGMENTS, readout.segments.size.toString()),
                ReadoutLine(ReadoutLabel.LAST_SEGMENT, formatter.length(readout.segments.last())),
            ) else emptyList()

            MeasureMode.AREA -> buildList {
                if (draft.closed) add(ReadoutLine(ReadoutLabel.PERIMETER, formatter.length(readout.totalLength)))
                if (draft.pins.size >= 2) add(ReadoutLine(ReadoutLabel.EDGES, readout.segments.size.toString()))
            }

            MeasureMode.HEIGHT -> emptyList()
        }

    private fun segmentsOf(
        draft: Draft,
        screenOf: Map<Long, ScreenPoint?>,
        liveEnd: ScreenPoint?,
        readout: Readout,
        formatter: MeasureFormatter,
    ): List<OverlaySegment> {
        val placed = draft.pins.map { screenOf[it.id] }
        val segments = mutableListOf<OverlaySegment>()
        placed.zipWithNext().forEachIndexed { index, (a, b) ->
            if (a != null && b != null) {
                segments += OverlaySegment(a, b, formatter.length(readout.segments[index]), live = false)
            }
        }
        if (draft.closed && placed.size >= 3) {
            val a = placed.last()
            val b = placed.first()
            if (a != null && b != null) {
                segments += OverlaySegment(a, b, formatter.length(readout.segments.last()), live = false)
            }
        }
        val last = placed.lastOrNull()
        if (liveEnd != null && last != null) {
            segments += OverlaySegment(last, liveEnd, formatter.length(readout.segments[placed.size - 1]), live = true)
        }
        return segments
    }

    private fun fillOf(draft: Draft, screenOf: Map<Long, ScreenPoint?>, liveEnd: ScreenPoint?): List<ScreenPoint> {
        if (draft.mode != MeasureMode.AREA) return emptyList()
        val corners = draft.pins.map { screenOf[it.id] ?: return emptyList() } + listOfNotNull(liveEnd)
        return if (corners.size >= 3) corners else emptyList()
    }
}
