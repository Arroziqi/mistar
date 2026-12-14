package io.github.arroziqi.mistar.feature.measure

import io.github.arroziqi.mistar.core.ar.ArFrameState
import io.github.arroziqi.mistar.core.ar.LimitReason
import io.github.arroziqi.mistar.core.ar.ReticleConstraint
import io.github.arroziqi.mistar.core.ar.SurfaceStatus
import io.github.arroziqi.mistar.core.ar.TrackingStatus
import io.github.arroziqi.mistar.core.measure.draft.Draft
import io.github.arroziqi.mistar.core.measure.draft.Readout
import io.github.arroziqi.mistar.core.measure.geometry.SurfaceSource
import io.github.arroziqi.mistar.core.measure.model.MeasureMode
import io.github.arroziqi.mistar.core.measure.units.MeasureFormatter
import io.github.arroziqi.mistar.feature.measure.MeasureUiState.Hint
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

        return MeasureUiState(
            mode = draft.mode,
            status = status,
            hint = hintOf(frame, draft, reticle != null, snapsToClose),
            headline = headlineOf(shown, readout, formatter),
            details = detailsOf(shown, readout, formatter),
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
}
