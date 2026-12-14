package io.github.arroziqi.mistar.core.ar

import android.app.Activity
import com.google.ar.core.ArCoreApk
import com.google.ar.core.CameraConfig
import com.google.ar.core.CameraConfigFilter
import com.google.ar.core.Config
import com.google.ar.core.Session
import com.google.ar.core.exceptions.CameraNotAvailableException
import com.google.ar.core.exceptions.UnavailableDeviceNotCompatibleException
import com.google.ar.core.exceptions.UnavailableException
import com.google.ar.core.exceptions.UnavailableUserDeclinedInstallationException
import java.util.EnumSet

/** Outcome of [ArSessionController.resume]. */
sealed interface ResumeResult {
    data object Ready : ResumeResult

    /** Google Play Services for AR is being installed; call resume again when the activity returns. */
    data object InstallRequested : ResumeResult

    data object UserDeclinedInstall : ResumeResult
    data object DeviceNotSupported : ResumeResult
    data object CameraUnavailable : ResumeResult
    data class Failed(val message: String) : ResumeResult
}

/**
 * Owns the single ARCore [Session]: install check, creation, configuration, pause and resume.
 *
 * Lifecycle calls happen on the main thread; the render thread only reads [session].
 */
class ArSessionController {

    @Volatile
    var session: Session? = null
        private set

    private var installRequested = false

    fun resume(activity: Activity): ResumeResult {
        return try {
            val current = session ?: run {
                val install = ArCoreApk.getInstance().requestInstall(activity, !installRequested)
                if (install == ArCoreApk.InstallStatus.INSTALL_REQUESTED) {
                    installRequested = true
                    return ResumeResult.InstallRequested
                }
                Session(activity).also { configure(it) }.also { session = it }
            }
            current.resume()
            ResumeResult.Ready
        } catch (e: UnavailableUserDeclinedInstallationException) {
            ResumeResult.UserDeclinedInstall
        } catch (e: UnavailableDeviceNotCompatibleException) {
            ResumeResult.DeviceNotSupported
        } catch (e: UnavailableException) {
            ResumeResult.Failed(e.message ?: e.javaClass.simpleName)
        } catch (e: CameraNotAvailableException) {
            ResumeResult.CameraUnavailable
        } catch (e: SecurityException) {
            ResumeResult.CameraUnavailable
        }
    }

    fun pause() {
        session?.pause()
    }

    fun close() {
        session?.close()
        session = null
    }

    private fun configure(session: Session) {
        chooseCameraConfig(session)
        val config = Config(session).apply {
            planeFindingMode = Config.PlaneFindingMode.HORIZONTAL
            focusMode = Config.FocusMode.AUTO
            lightEstimationMode = Config.LightEstimationMode.DISABLED
            // Depth stays off: measuring uses planes and feature points, and with depth on,
            // Frame.hitTest also queries depth, which is often not ready and logs an error per call.
            depthMode = Config.DepthMode.DISABLED
            updateMode = Config.UpdateMode.LATEST_CAMERA_IMAGE
        }
        session.configure(config)
    }

    /**
     * Asks for a 30 fps camera stream without a hardware depth sensor, at the highest resolution on
     * offer, instead of leaving the choice to ARCore.
     *
     * A 60 fps stream doubles the frames the tracker has to line up with the IMU, and on some
     * phones the two drift out of step, so the pose wanders. A sharper image gives the tracker more
     * features to follow. If anything fails, ARCore keeps its own default.
     */
    private fun chooseCameraConfig(session: Session) {
        runCatching {
            val filter = CameraConfigFilter(session)
                .setTargetFps(EnumSet.of(CameraConfig.TargetFps.TARGET_FPS_30))
                .setDepthSensorUsage(EnumSet.of(CameraConfig.DepthSensorUsage.DO_NOT_USE))
            session.getSupportedCameraConfigs(filter)
                .maxByOrNull { it.textureSize.width * it.textureSize.height }
                ?.let(session::setCameraConfig)
        }
    }
}
