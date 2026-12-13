package io.github.arroziqi.mistar.feature.measure

import io.github.arroziqi.mistar.core.ar.GuideLine
import io.github.arroziqi.mistar.core.ar.ReticleKind
import io.github.arroziqi.mistar.core.measure.geometry.ScreenPoint
import io.github.arroziqi.mistar.core.measure.model.MeasureMode

/**
 * Everything the measuring screen draws, already formatted.
 *
 * Text that needs translating is carried as enums ([Status], [Hint], [ReadoutLabel]) and resolved
 * to string resources in the UI, so the ViewModel stays free of Android resources and testable.
 */
data class MeasureUiState(
    val mode: MeasureMode = MeasureMode.DISTANCE,
    val status: Status = Status.STARTING,
    val hint: Hint = Hint.MOVE_PHONE,
    val headline: String? = null,
    val details: List<ReadoutLine> = emptyList(),
    val overlay: Overlay = Overlay(),
    val canPlace: Boolean = false,
    val canUndo: Boolean = false,
    val canClose: Boolean = false,
    val canSave: Boolean = false,
    val showsCloseAction: Boolean = false,
) {
    enum class Status { STARTING, SEARCHING, READY, ESTIMATED_SURFACE, MOVING_TOO_FAST, TOO_DARK, LOW_DETAIL, LOST, CAMERA_UNAVAILABLE }

    enum class Hint {
        MOVE_PHONE, AIM_AT_SURFACE,
        DISTANCE_START, DISTANCE_NEXT, DISTANCE_DONE,
        AREA_START, AREA_NEXT, AREA_CLOSE, AREA_DONE,
        HEIGHT_BASE, HEIGHT_TOP, HEIGHT_DONE,
    }

    enum class ReadoutLabel { SEGMENTS, PERIMETER, EDGES, LAST_SEGMENT }

    data class ReadoutLine(val label: ReadoutLabel, val value: String)

    data class Overlay(
        val pins: List<OverlayPin> = emptyList(),
        val segments: List<OverlaySegment> = emptyList(),
        val fill: List<ScreenPoint> = emptyList(),
        val reticle: OverlayReticle? = null,
        val guide: GuideLine? = null,
    )

    data class OverlayPin(val at: ScreenPoint, val highlighted: Boolean)

    data class OverlaySegment(val start: ScreenPoint, val end: ScreenPoint, val label: String, val live: Boolean)

    data class OverlayReticle(val at: ScreenPoint, val kind: ReticleKind, val snapsToClose: Boolean)
}

/** One-shot things the screen reacts to once: haptics and short messages. */
sealed interface MeasureEffect {
    data object PinPlaced : MeasureEffect
    data object ShapeClosed : MeasureEffect
    data object Rejected : MeasureEffect
    data class Saved(val name: String) : MeasureEffect
    data object TrackingReset : MeasureEffect
}
