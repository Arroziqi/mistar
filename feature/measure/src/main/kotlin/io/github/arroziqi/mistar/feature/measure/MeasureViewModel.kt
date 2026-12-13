package io.github.arroziqi.mistar.feature.measure

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import io.github.arroziqi.mistar.core.ar.MeasureSession
import io.github.arroziqi.mistar.core.measure.draft.Draft
import io.github.arroziqi.mistar.core.measure.draft.Placement
import io.github.arroziqi.mistar.core.measure.history.MeasurementRepository
import io.github.arroziqi.mistar.core.measure.history.SavedMeasurement
import io.github.arroziqi.mistar.core.measure.history.SettingsRepository
import io.github.arroziqi.mistar.core.measure.history.UserSettings
import io.github.arroziqi.mistar.core.measure.model.MeasureMode
import io.github.arroziqi.mistar.core.measure.units.MeasureFormatter
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

/**
 * Holds the [Draft] being measured and turns AR frames into [MeasureUiState].
 *
 * The draft is the single source of truth for what the user measured; the AR engine only keeps an
 * anchor per pin and reports refined positions, which are folded back into the draft every frame.
 */
class MeasureViewModel(
    private val session: MeasureSession,
    private val measurements: MeasurementRepository,
    settingsRepository: SettingsRepository,
    private val clock: () -> Long = System::currentTimeMillis,
    private val newId: () -> String = { UUID.randomUUID().toString() },
) : ViewModel() {

    private val draft = MutableStateFlow(Draft(MeasureMode.DISTANCE))
    private var nextPinId = 0L

    private val effectChannel = Channel<MeasureEffect>(Channel.BUFFERED)
    val effects: Flow<MeasureEffect> = effectChannel.receiveAsFlow()

    val settings: StateFlow<UserSettings> =
        settingsRepository.settings.stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    val uiState: StateFlow<MeasureUiState> =
        combine(session.frames, draft, settings) { frame, draft, settings ->
            MeasureReducer.reduce(frame, draft, MeasureFormatter(settings.unit))
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), MeasureUiState())

    init {
        viewModelScope.launch {
            session.frames.collect { frame ->
                draft.update { it.withPositions(frame.pins.associate { pin -> pin.id to pin.world }) }
            }
        }
        viewModelScope.launch {
            draft.map(MeasureReducer::constraintFor).distinctUntilChanged().collect(session::setConstraint)
        }
        viewModelScope.launch {
            // A tracker reset moves the world under existing pins: start the measurement over.
            session.frames.map { it.trackerResets }.distinctUntilChanged().drop(1).collect {
                if (!draft.value.isEmpty) {
                    clearPins()
                    effectChannel.send(MeasureEffect.TrackingReset)
                }
            }
        }
    }

    fun onModeSelected(mode: MeasureMode) {
        if (mode == draft.value.mode) return
        session.clearPins()
        draft.update { it.switchedTo(mode) }
    }

    fun onPlacePin() {
        val reticle = session.frames.value.reticle ?: return
        when (val result = draft.value.place(reticle.world, nextPinId)) {
            is Placement.Added -> {
                nextPinId += 1
                session.addPin(result.pin.id, result.pin.position)
                draft.value = result.draft
                effectChannel.trySend(MeasureEffect.PinPlaced)
            }

            is Placement.Closed -> {
                draft.value = result.draft
                effectChannel.trySend(MeasureEffect.ShapeClosed)
            }

            is Placement.Rejected -> effectChannel.trySend(MeasureEffect.Rejected)
        }
    }

    fun onCloseShape() {
        val current = draft.value
        if (!current.canClose) return
        draft.value = current.close()
        effectChannel.trySend(MeasureEffect.ShapeClosed)
    }

    fun onUndo() {
        val current = draft.value
        if (!current.closed) current.lastPin?.let { session.removePin(it.id) }
        draft.value = current.undo()
    }

    fun onClear() = clearPins()

    fun onResetSurface() {
        clearPins()
        session.resetSurface()
    }

    fun onSave(name: String) {
        val current = draft.value
        if (!current.isComplete) return
        val measurement = SavedMeasurement(
            id = newId(),
            name = name.trim().ifEmpty { defaultName(current.mode) },
            mode = current.mode,
            points = current.pins.map { it.position },
            closed = current.closed,
            createdAtEpochMillis = clock(),
        )
        viewModelScope.launch {
            measurements.save(measurement)
            clearPins()
            effectChannel.send(MeasureEffect.Saved(measurement.name))
        }
    }

    private fun clearPins() {
        session.clearPins()
        draft.update { it.cleared() }
    }

    private fun defaultName(mode: MeasureMode): String = when (mode) {
        MeasureMode.DISTANCE -> "Distance"
        MeasureMode.AREA -> "Area"
        MeasureMode.HEIGHT -> "Height"
    }

    companion object {
        private const val STOP_TIMEOUT_MS = 5_000L

        fun factory(dependencies: MeasureDependencies): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                MeasureViewModel(dependencies.session, dependencies.measurements, dependencies.settings)
            }
        }
    }
}
