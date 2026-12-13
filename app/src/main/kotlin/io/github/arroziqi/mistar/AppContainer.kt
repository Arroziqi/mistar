package io.github.arroziqi.mistar

import android.content.Context
import io.github.arroziqi.mistar.core.ar.ArSessionController
import io.github.arroziqi.mistar.core.ar.MeasureEngine
import io.github.arroziqi.mistar.core.data.FileMeasurementRepository
import io.github.arroziqi.mistar.core.data.PreferencesSettingsRepository
import io.github.arroziqi.mistar.core.measure.history.MeasurementRepository
import io.github.arroziqi.mistar.core.measure.history.SettingsRepository
import io.github.arroziqi.mistar.feature.measure.MeasureDependencies
import java.io.File

/**
 * Manual dependency injection: every long-lived object is built here, once.
 *
 * The graph is a handful of objects, so a DI framework would add build time and indirection
 * without removing any real complexity. See docs/adr/0003-manual-dependency-injection.md.
 */
class AppContainer(context: Context) {

    private val appContext = context.applicationContext

    val measurements: MeasurementRepository by lazy {
        FileMeasurementRepository(File(appContext.filesDir, "measurements.json"))
    }

    val settings: SettingsRepository by lazy {
        PreferencesSettingsRepository(appContext.getSharedPreferences("settings", Context.MODE_PRIVATE))
    }

    /** The ARCore session and the measuring loop live as long as the app, so pins survive rotation. */
    private val arController by lazy { ArSessionController() }
    private val engine by lazy { MeasureEngine(arController) }

    val measure: MeasureDependencies by lazy {
        MeasureDependencies(arController, engine, measurements, settings)
    }
}
