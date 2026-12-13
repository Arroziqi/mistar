package io.github.arroziqi.mistar.core.measure.history

import io.github.arroziqi.mistar.core.measure.units.LengthUnit
import kotlinx.coroutines.flow.Flow

data class UserSettings(
    val unit: LengthUnit = LengthUnit.CENTIMETER,
    val hapticsEnabled: Boolean = true,
)

/** User preferences. Implemented in `:core:data`. */
interface SettingsRepository {
    val settings: Flow<UserSettings>

    suspend fun setUnit(unit: LengthUnit)

    suspend fun setHapticsEnabled(enabled: Boolean)
}
