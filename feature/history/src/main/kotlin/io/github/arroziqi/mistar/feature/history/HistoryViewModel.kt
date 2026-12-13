package io.github.arroziqi.mistar.feature.history

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.arroziqi.mistar.core.measure.geometry.PlanPoint
import io.github.arroziqi.mistar.core.measure.geometry.PlanView
import io.github.arroziqi.mistar.core.measure.history.MeasurementRepository
import io.github.arroziqi.mistar.core.measure.history.SavedMeasurement
import io.github.arroziqi.mistar.core.measure.history.SettingsRepository
import io.github.arroziqi.mistar.core.measure.model.MeasureMode
import io.github.arroziqi.mistar.core.measure.units.MeasureFormatter
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** A saved measurement prepared for display in the user's current unit. */
data class HistoryItem(
    val id: String,
    val name: String,
    val mode: MeasureMode,
    val createdAtEpochMillis: Long,
    val headline: String,
    val shape: List<PlanPoint>,
    val closed: Boolean,
    val facts: List<Fact>,
)

/** One labelled value on the detail screen. [index] numbers segments and edges. */
data class Fact(val kind: Kind, val value: String, val index: Int = 0) {
    enum class Kind { TOTAL, AREA, PERIMETER, HEIGHT, SEGMENTS, SEGMENT, EDGE }
}

data class HistoryUiState(val loading: Boolean = true, val items: List<HistoryItem> = emptyList())

class HistoryViewModel(
    private val repository: MeasurementRepository,
    settings: SettingsRepository,
) : ViewModel() {

    val state: StateFlow<HistoryUiState> =
        combine(repository.measurements, settings.settings) { list, prefs ->
            val formatter = MeasureFormatter(prefs.unit)
            HistoryUiState(loading = false, items = list.map { it.toItem(formatter) })
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HistoryUiState())

    fun rename(id: String, name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        viewModelScope.launch { repository.rename(id, trimmed) }
    }

    fun delete(id: String) {
        viewModelScope.launch { repository.delete(id) }
    }

    companion object {
        fun factory(repository: MeasurementRepository, settings: SettingsRepository): ViewModelProvider.Factory =
            viewModelFactory { initializer { HistoryViewModel(repository, settings) } }
    }
}

internal fun SavedMeasurement.toItem(formatter: MeasureFormatter): HistoryItem {
    val r = readout
    val facts = buildList {
        when (mode) {
            MeasureMode.DISTANCE -> {
                add(Fact(Fact.Kind.TOTAL, formatter.length(r.totalLength)))
                if (r.segments.size > 1) {
                    r.segments.forEachIndexed { i, s -> add(Fact(Fact.Kind.SEGMENT, formatter.length(s), i + 1)) }
                }
            }

            MeasureMode.AREA -> {
                r.area?.let { add(Fact(Fact.Kind.AREA, formatter.area(it))) }
                add(Fact(Fact.Kind.PERIMETER, formatter.length(r.totalLength)))
                r.segments.forEachIndexed { i, s -> add(Fact(Fact.Kind.EDGE, formatter.length(s), i + 1)) }
            }

            MeasureMode.HEIGHT -> r.height?.let { add(Fact(Fact.Kind.HEIGHT, formatter.length(it))) }
        }
    }
    val headline = when (mode) {
        MeasureMode.DISTANCE -> formatter.length(r.totalLength)
        MeasureMode.AREA -> r.area?.let(formatter::area) ?: formatter.length(r.totalLength)
        MeasureMode.HEIGHT -> r.height?.let(formatter::length).orEmpty()
    }
    return HistoryItem(id, name, mode, createdAtEpochMillis, headline, PlanView.of(mode, points), closed, facts)
}
