package io.github.arroziqi.mistar.feature.measure.ui

import androidx.annotation.StringRes
import io.github.arroziqi.mistar.core.measure.model.MeasureMode
import io.github.arroziqi.mistar.feature.measure.MeasureUiState.Hint
import io.github.arroziqi.mistar.feature.measure.MeasureUiState.ReadoutLabel
import io.github.arroziqi.mistar.feature.measure.MeasureUiState.Status
import io.github.arroziqi.mistar.feature.measure.R

/** Resolves the UI state's enums to string resources. */
internal object Strings {

    @StringRes
    fun of(mode: MeasureMode): Int = when (mode) {
        MeasureMode.DISTANCE -> R.string.mode_distance
        MeasureMode.AREA -> R.string.mode_area
        MeasureMode.HEIGHT -> R.string.mode_height
    }

    @StringRes
    fun of(status: Status): Int = when (status) {
        Status.STARTING -> R.string.status_starting
        Status.SEARCHING -> R.string.status_searching
        Status.READY -> R.string.status_ready
        Status.ESTIMATED_SURFACE -> R.string.status_estimated
        Status.MOVING_TOO_FAST -> R.string.status_too_fast
        Status.TOO_DARK -> R.string.status_too_dark
        Status.LOW_DETAIL -> R.string.status_low_detail
        Status.LOST -> R.string.status_lost
        Status.CAMERA_UNAVAILABLE -> R.string.status_camera_unavailable
    }

    @StringRes
    fun of(hint: Hint): Int = when (hint) {
        Hint.MOVE_PHONE -> R.string.hint_move_phone
        Hint.AIM_AT_SURFACE -> R.string.hint_aim
        Hint.DISTANCE_START -> R.string.hint_distance_start
        Hint.DISTANCE_NEXT -> R.string.hint_distance_next
        Hint.DISTANCE_DONE -> R.string.hint_distance_done
        Hint.AREA_START -> R.string.hint_area_start
        Hint.AREA_NEXT -> R.string.hint_area_next
        Hint.AREA_CLOSE -> R.string.hint_area_close
        Hint.AREA_DONE -> R.string.hint_area_done
        Hint.HEIGHT_BASE -> R.string.hint_height_base
        Hint.HEIGHT_TOP -> R.string.hint_height_top
        Hint.HEIGHT_DONE -> R.string.hint_height_done
    }

    @StringRes
    fun of(label: ReadoutLabel): Int = when (label) {
        ReadoutLabel.SEGMENTS -> R.string.readout_segments
        ReadoutLabel.PERIMETER -> R.string.readout_perimeter
        ReadoutLabel.EDGES -> R.string.readout_edges
        ReadoutLabel.LAST_SEGMENT -> R.string.readout_last_segment
    }
}
