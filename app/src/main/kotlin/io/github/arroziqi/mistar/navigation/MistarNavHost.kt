package io.github.arroziqi.mistar.navigation

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.arroziqi.mistar.AppContainer
import io.github.arroziqi.mistar.feature.history.HistoryRoute
import io.github.arroziqi.mistar.feature.history.HistoryViewModel
import io.github.arroziqi.mistar.feature.measure.ui.MeasureRoute
import io.github.arroziqi.mistar.feature.settings.SettingsRoute

/** The three destinations. Measure is the root; the others sit on top of it. */
enum class Destination { MEASURE, HISTORY, SETTINGS }

/**
 * Three screens with no deep links do not need a navigation library: the current destination is
 * one saveable value, and the system back gesture returns to Measure.
 */
@Composable
fun MistarNavHost(container: AppContainer) {
    var destination by rememberSaveable { mutableStateOf(Destination.MEASURE) }
    var openMeasurement by rememberSaveable { mutableStateOf<String?>(null) }

    BackHandler(enabled = destination != Destination.MEASURE) {
        if (destination == Destination.HISTORY && openMeasurement != null) {
            openMeasurement = null
        } else {
            destination = Destination.MEASURE
        }
    }

    AnimatedContent(
        targetState = destination,
        transitionSpec = { fadeIn() togetherWith fadeOut() },
        label = "destination",
    ) { target ->
        when (target) {
            Destination.MEASURE -> MeasureRoute(
                dependencies = container.measure,
                onOpenHistory = { destination = Destination.HISTORY },
                onOpenSettings = { destination = Destination.SETTINGS },
            )

            Destination.HISTORY -> HistoryRoute(
                viewModel = viewModel(factory = HistoryViewModel.factory(container.measurements, container.settings)),
                selectedId = openMeasurement,
                onSelect = { openMeasurement = it },
                onBack = { destination = Destination.MEASURE },
            )

            Destination.SETTINGS -> SettingsRoute(
                repository = container.settings,
                onBack = { destination = Destination.MEASURE },
            )
        }
    }
}
