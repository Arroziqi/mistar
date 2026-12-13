package io.github.arroziqi.mistar.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.arroziqi.mistar.core.designsystem.theme.MistarColors
import io.github.arroziqi.mistar.core.measure.history.SettingsRepository
import io.github.arroziqi.mistar.core.measure.history.UserSettings
import io.github.arroziqi.mistar.core.measure.units.LengthUnit
import io.github.arroziqi.mistar.core.measure.units.MeasureFormatter
import io.github.arroziqi.mistar.core.measure.units.UnitSystem
import kotlinx.coroutines.launch

/**
 * Settings are two independent values written straight to the repository, so this screen talks to
 * it directly instead of going through a ViewModel that would only forward calls.
 */
@Composable
fun SettingsRoute(repository: SettingsRepository, onBack: () -> Unit) {
    val settings by repository.settings.collectAsStateWithLifecycle(UserSettings())
    val scope = rememberCoroutineScope()
    SettingsScreen(
        settings = settings,
        onUnit = { scope.launch { repository.setUnit(it) } },
        onHaptics = { scope.launch { repository.setHapticsEnabled(it) } },
        onBack = onBack,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsScreen(
    settings: UserSettings,
    onUnit: (LengthUnit) -> Unit,
    onHaptics: (Boolean) -> Unit,
    onBack: () -> Unit,
) {
    Scaffold(
        containerColor = MistarColors.Ink,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.settings_back))
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MistarColors.Ink),
            )
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Section(stringResource(R.string.settings_units), stringResource(R.string.settings_units_body)) {
                UnitSystem.entries.forEach { system ->
                    Text(
                        stringResource(if (system == UnitSystem.METRIC) R.string.settings_metric else R.string.settings_imperial),
                        style = MaterialTheme.typography.labelLarge,
                        color = MistarColors.Mist,
                        modifier = Modifier.padding(start = 4.dp, top = 8.dp),
                    )
                    LengthUnit.entries.filter { it.system == system }.forEach { unit ->
                        UnitRow(unit, selected = unit == settings.unit) { onUnit(unit) }
                    }
                }
            }
            Section(stringResource(R.string.settings_haptics), stringResource(R.string.settings_haptics_body)) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable(role = Role.Switch) { onHaptics(!settings.hapticsEnabled) }
                        .padding(horizontal = 4.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(stringResource(R.string.settings_haptics), Modifier.weight(1f))
                    Switch(
                        checked = settings.hapticsEnabled,
                        onCheckedChange = null,
                        colors = SwitchDefaults.colors(checkedTrackColor = MistarColors.Volt, checkedThumbColor = MistarColors.Ink),
                    )
                }
            }
            Section(stringResource(R.string.settings_about), stringResource(R.string.settings_about_body)) {}
        }
    }
}

@Composable
private fun Section(title: String, body: String, content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(MistarColors.Graphite)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(body, style = MaterialTheme.typography.bodySmall, color = MistarColors.Mist)
        content()
    }
}

@Composable
private fun UnitRow(unit: LengthUnit, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RadioButton(selected = selected, onClick = null, colors = RadioButtonDefaults.colors(selectedColor = MistarColors.Volt))
        Text(stringResource(labelOf(unit)), Modifier.weight(1f).padding(start = 8.dp))
        // A sample reading shows what the unit looks like before choosing it.
        Text(MeasureFormatter(unit).length(SAMPLE_METERS), color = MistarColors.Mist, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun labelOf(unit: LengthUnit): Int = when (unit) {
    LengthUnit.METER -> R.string.unit_meter
    LengthUnit.CENTIMETER -> R.string.unit_centimeter
    LengthUnit.MILLIMETER -> R.string.unit_millimeter
    LengthUnit.FOOT_INCH -> R.string.unit_foot_inch
    LengthUnit.INCH -> R.string.unit_inch
}

private const val SAMPLE_METERS = 1.524f
