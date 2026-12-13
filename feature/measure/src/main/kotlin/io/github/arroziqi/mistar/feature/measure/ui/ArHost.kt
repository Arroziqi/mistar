package io.github.arroziqi.mistar.feature.measure.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import io.github.arroziqi.mistar.core.ar.ArSessionController
import io.github.arroziqi.mistar.core.ar.MeasureEngine
import io.github.arroziqi.mistar.core.ar.MeasureSurfaceView
import io.github.arroziqi.mistar.core.ar.ResumeResult
import io.github.arroziqi.mistar.core.designsystem.theme.MistarColors
import io.github.arroziqi.mistar.feature.measure.R

/**
 * Gets the camera permission and ARCore ready, then shows the camera view with [content] on top.
 *
 * The ARCore session follows the screen's lifecycle: it resumes on ON_RESUME and pauses on
 * ON_PAUSE, together with the GL view, as ARCore requires.
 */
@Composable
internal fun ArHost(
    controller: ArSessionController,
    engine: MeasureEngine,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { hasPermission = it }

    if (!hasPermission) {
        Blocker(
            title = stringResource(R.string.permission_title),
            body = stringResource(R.string.permission_body),
            action = stringResource(R.string.permission_grant),
            onAction = { launcher.launch(Manifest.permission.CAMERA) },
        )
        return
    }

    val activity = context as Activity
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    var result by remember { mutableStateOf<ResumeResult?>(null) }
    var view by remember { mutableStateOf<MeasureSurfaceView?>(null) }
    var attempt by remember { mutableStateOf(0) }

    // Not keyed on `view`: the observer reads it when an event arrives. Keying on it would pause
    // and resume the ARCore session again as soon as the view is created, delaying tracking.
    DisposableEffect(lifecycle, attempt) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    result = controller.resume(activity)
                    if (result == ResumeResult.Ready) view?.onResume()
                }

                Lifecycle.Event.ON_PAUSE -> {
                    view?.onPause()
                    controller.pause()
                }

                else -> Unit
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            view?.onPause()
            controller.pause()
        }
    }

    Box(Modifier.fillMaxSize()) {
        AndroidView(
            factory = { MeasureSurfaceView(it, engine).also { created -> view = created } },
            modifier = Modifier.fillMaxSize(),
        )
        when (val r = result) {
            ResumeResult.Ready -> content()
            null, ResumeResult.InstallRequested -> Loading(stringResource(R.string.ar_installing).takeIf { r != null })
            else -> Blocker(
                title = when (r) {
                    ResumeResult.UserDeclinedInstall -> stringResource(R.string.ar_declined)
                    ResumeResult.DeviceNotSupported -> stringResource(R.string.ar_unsupported)
                    ResumeResult.CameraUnavailable -> stringResource(R.string.ar_camera_unavailable)
                    is ResumeResult.Failed -> stringResource(R.string.ar_failed, r.message)
                    else -> ""
                },
                body = null,
                action = stringResource(R.string.ar_retry).takeIf { r != ResumeResult.DeviceNotSupported },
                onAction = { attempt++ },
            )
        }
    }
}

@Composable
private fun Loading(message: String?) {
    Column(
        Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        CircularProgressIndicator(color = MistarColors.Volt)
        if (message != null) Text(message, color = MistarColors.Paper)
    }
}

@Composable
private fun Blocker(title: String, body: String?, action: String?, onAction: () -> Unit) {
    Column(
        Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(Icons.Rounded.CameraAlt, contentDescription = null, tint = MistarColors.Volt, modifier = Modifier.size(48.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
        if (body != null) {
            Text(body, color = MistarColors.Mist, textAlign = TextAlign.Center)
        }
        if (action != null) {
            Button(onClick = onAction) { Text(action) }
        }
    }
}
