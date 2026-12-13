package io.github.arroziqi.mistar.feature.measure

import io.github.arroziqi.mistar.core.ar.ArSessionController
import io.github.arroziqi.mistar.core.ar.MeasureEngine
import io.github.arroziqi.mistar.core.measure.history.MeasurementRepository
import io.github.arroziqi.mistar.core.measure.history.SettingsRepository

/** What the measure feature needs from the app. Built once in the app's container. */
class MeasureDependencies(
    val controller: ArSessionController,
    val engine: MeasureEngine,
    val measurements: MeasurementRepository,
    val settings: SettingsRepository,
) {
    val session get() = engine
}
