package io.github.arroziqi.mistar.core.ar

import android.app.Activity
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Config
import com.google.ar.core.Session
import com.google.ar.core.exceptions.CameraNotAvailableException
import com.google.ar.core.exceptions.UnavailableDeviceNotCompatibleException
import com.google.ar.core.exceptions.UnavailableException
import com.google.ar.core.exceptions.UnavailableUserDeclinedInstallationException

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
}
