package io.github.arroziqi.mistar.core.data

import android.content.SharedPreferences
import io.github.arroziqi.mistar.core.measure.history.SettingsRepository
import io.github.arroziqi.mistar.core.measure.history.UserSettings
import io.github.arroziqi.mistar.core.measure.units.LengthUnit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Settings in [SharedPreferences]: two values do not justify another dependency. */
class PreferencesSettingsRepository(private val preferences: SharedPreferences) : SettingsRepository {

    private val state = MutableStateFlow(read())

    override val settings: Flow<UserSettings> = state.asStateFlow()

    override suspend fun setUnit(unit: LengthUnit) {
        preferences.edit().putString(KEY_UNIT, unit.name).apply()
        state.value = read()
    }

    override suspend fun setHapticsEnabled(enabled: Boolean) {
        preferences.edit().putBoolean(KEY_HAPTICS, enabled).apply()
        state.value = read()
    }

    private fun read(): UserSettings {
        val defaults = UserSettings()
        val unit = preferences.getString(KEY_UNIT, null)
            ?.let { name -> LengthUnit.entries.firstOrNull { it.name == name } }
            ?: defaults.unit
        return UserSettings(
            unit = unit,
            hapticsEnabled = preferences.getBoolean(KEY_HAPTICS, defaults.hapticsEnabled),
        )
    }

    private companion object {
        const val KEY_UNIT = "unit"
        const val KEY_HAPTICS = "haptics"
    }
}
