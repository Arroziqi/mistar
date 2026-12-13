package io.github.arroziqi.mistar.feature.measure.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CropSquare
import androidx.compose.material.icons.rounded.Height
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Polyline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.arroziqi.mistar.core.designsystem.component.GlassPanel
import io.github.arroziqi.mistar.core.designsystem.component.ModeOption
import io.github.arroziqi.mistar.core.designsystem.component.ModeSwitcher
import io.github.arroziqi.mistar.core.designsystem.component.PillTone
import io.github.arroziqi.mistar.core.designsystem.component.RoundIconButton
import io.github.arroziqi.mistar.core.designsystem.component.StatusPill
import io.github.arroziqi.mistar.core.designsystem.theme.MistarColors
import io.github.arroziqi.mistar.core.designsystem.theme.ReadoutTextStyle
import io.github.arroziqi.mistar.core.measure.model.MeasureMode
import io.github.arroziqi.mistar.feature.measure.MeasureDependencies
import io.github.arroziqi.mistar.feature.measure.MeasureEffect
import io.github.arroziqi.mistar.feature.measure.MeasureUiState
import io.github.arroziqi.mistar.feature.measure.MeasureUiState.Status
import io.github.arroziqi.mistar.feature.measure.MeasureViewModel
import io.github.arroziqi.mistar.feature.measure.R

/** The measuring screen: camera, overlay, readout card and controls. */
@Composable
fun MeasureRoute(
    dependencies: MeasureDependencies,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val viewModel: MeasureViewModel = viewModel(factory = MeasureViewModel.factory(dependencies))
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val view = LocalView.current
    val context = LocalContext.current
    val haptics by rememberUpdatedState(settings.hapticsEnabled)

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            fun buzz(type: Int) {
                if (haptics) view.performHapticFeedback(type)
            }
            when (effect) {
                MeasureEffect.PinPlaced -> buzz(HapticFeedbackConstants.VIRTUAL_KEY)
                MeasureEffect.ShapeClosed -> buzz(HapticFeedbackConstants.CONFIRM)
                MeasureEffect.Rejected -> buzz(HapticFeedbackConstants.REJECT)
                is MeasureEffect.Saved -> snackbar.showSnackbar(context.getString(R.string.saved_message, effect.name))
                MeasureEffect.TrackingReset -> snackbar.showSnackbar(context.getString(R.string.tracking_reset_message))
            }
        }
    }

    ArHost(controller = dependencies.controller, engine = dependencies.engine) {
        MeasureScreen(
            state = state,
            onModeSelected = viewModel::onModeSelected,
            onPlace = viewModel::onPlacePin,
            onUndo = viewModel::onUndo,
            onClear = viewModel::onClear,
            onCloseShape = viewModel::onCloseShape,
            onRescan = viewModel::onResetSurface,
            onSave = viewModel::onSave,
            onOpenHistory = onOpenHistory,
            onOpenSettings = onOpenSettings,
        )
        SnackbarHost(snackbar, Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 220.dp), snackbar = {
            GlassPanel { Text(it.visuals.message, Modifier.padding(16.dp), color = MistarColors.Paper) }
        })
    }
}

@Composable
internal fun MeasureScreen(
    state: MeasureUiState,
    onModeSelected: (MeasureMode) -> Unit,
    onPlace: () -> Unit,
    onUndo: () -> Unit,
    onClear: () -> Unit,
    onCloseShape: () -> Unit,
    onRescan: () -> Unit,
    onSave: (String) -> Unit,
    onOpenHistory: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    var saving by rememberSaveable { mutableStateOf(false) }

    Box(Modifier.fillMaxSize()) {
        MeasureOverlay(state.overlay, Modifier.fillMaxSize())

        // Top: status and navigation.
        Row(
            Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            RoundIconButton(Icons.Rounded.History, stringResource(R.string.action_history), onOpenHistory)
            Spacer(Modifier.weight(1f))
            StatusPill(
                text = stringResource(Strings.of(state.status)),
                tone = toneOf(state.status),
                modifier = Modifier.clickable(role = Role.Button, onClick = onRescan),
            )
            Spacer(Modifier.weight(1f))
            RoundIconButton(Icons.Rounded.Settings, stringResource(R.string.action_settings), onOpenSettings)
        }

        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            ReadoutCard(state)
            Controls(
                state = state,
                onPlace = onPlace,
                onUndo = onUndo,
                onClear = onClear,
                onCloseShape = onCloseShape,
                onSave = { saving = true },
            )
            ModeSwitcher(
                options = listOf(
                    ModeOption(MeasureMode.DISTANCE, stringResource(R.string.mode_distance), Icons.Rounded.Straighten),
                    ModeOption(MeasureMode.AREA, stringResource(R.string.mode_area), Icons.Rounded.CropSquare),
                    ModeOption(MeasureMode.HEIGHT, stringResource(R.string.mode_height), Icons.Rounded.Height),
                ),
                selected = state.mode,
                onSelect = onModeSelected,
            )
        }
    }

    if (saving) {
        SaveDialog(
            summary = state.headline,
            onSave = {
                saving = false
                onSave(it)
            },
            onDismiss = { saving = false },
        )
    }
}

@Composable
private fun ReadoutCard(state: MeasureUiState) {
    GlassPanel(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedContent(
                    targetState = state.headline,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "headline",
                    modifier = Modifier.weight(1f),
                ) { headline ->
                    Text(
                        text = headline ?: stringResource(R.string.readout_empty),
                        style = ReadoutTextStyle,
                        color = if (headline == null) MistarColors.Mist else MistarColors.Volt,
                    )
                }
                state.details.forEach { line ->
                    Column(Modifier.padding(start = 16.dp), horizontalAlignment = Alignment.End) {
                        Text(stringResource(Strings.of(line.label)), style = MaterialTheme.typography.labelSmall, color = MistarColors.Mist)
                        Text(line.value, style = MaterialTheme.typography.titleMedium, color = MistarColors.Paper)
                    }
                }
            }
            Text(
                stringResource(Strings.of(state.hint)),
                style = MaterialTheme.typography.bodyMedium,
                color = MistarColors.Mist,
            )
        }
    }
}

@Composable
private fun Controls(
    state: MeasureUiState,
    onPlace: () -> Unit,
    onUndo: () -> Unit,
    onClear: () -> Unit,
    onCloseShape: () -> Unit,
    onSave: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        RoundIconButton(Icons.Rounded.Close, stringResource(R.string.action_clear), onClear, enabled = state.canUndo)
        RoundIconButton(Icons.AutoMirrored.Rounded.Undo, stringResource(R.string.action_undo), onUndo, enabled = state.canUndo)
        PlaceButton(enabled = state.canPlace, onClick = onPlace)
        when {
            state.showsCloseAction -> RoundIconButton(
                Icons.Rounded.Polyline,
                stringResource(R.string.action_close_shape),
                onCloseShape,
                enabled = state.canClose,
            )

            else -> Spacer(Modifier.width(48.dp))
        }
        RoundIconButton(
            icon = Icons.Rounded.Save,
            contentDescription = stringResource(R.string.action_save),
            onClick = onSave,
            enabled = state.canSave,
            container = if (state.canSave) MistarColors.Volt else MistarColors.Glass,
            tint = if (state.canSave) MistarColors.Ink else MistarColors.Paper,
        )
    }
}

/** The big shutter-style button that drops a pin where the lens points. */
@Composable
private fun PlaceButton(enabled: Boolean, onClick: () -> Unit) {
    val label = stringResource(R.string.action_place)
    Box(
        Modifier
            .size(76.dp)
            .clip(CircleShape)
            .background(MistarColors.Paper.copy(alpha = 0.18f))
            .padding(6.dp)
            .clip(CircleShape)
            .background(MistarColors.Volt)
            .clickable(enabled = enabled, role = Role.Button, onClickLabel = label, onClick = onClick)
            .alpha(if (enabled) 1f else 0.4f),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.Add, contentDescription = label, tint = MistarColors.Ink, modifier = Modifier.size(34.dp))
    }
}

private fun toneOf(status: Status): PillTone = when (status) {
    Status.READY -> PillTone.Good
    Status.ESTIMATED_SURFACE, Status.MOVING_TOO_FAST, Status.TOO_DARK, Status.LOW_DETAIL -> PillTone.Warning
    Status.LOST, Status.CAMERA_UNAVAILABLE -> PillTone.Error
    Status.STARTING, Status.SEARCHING -> PillTone.Neutral
}
