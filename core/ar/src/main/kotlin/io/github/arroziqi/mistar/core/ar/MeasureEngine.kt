package io.github.arroziqi.mistar.core.ar

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.util.Log
import android.view.Surface
import com.google.ar.core.Anchor
import com.google.ar.core.Frame
import com.google.ar.core.Plane
import com.google.ar.core.Point
import com.google.ar.core.Pose
import com.google.ar.core.Session
import com.google.ar.core.TrackingFailureReason
import com.google.ar.core.TrackingState
import com.google.ar.core.exceptions.CameraNotAvailableException
import com.google.ar.core.exceptions.SessionPausedException
import io.github.arroziqi.mistar.core.ar.render.CameraBackgroundRenderer
import io.github.arroziqi.mistar.core.measure.geometry.Mat4
import io.github.arroziqi.mistar.core.measure.geometry.Projector
import io.github.arroziqi.mistar.core.measure.geometry.Ray
import io.github.arroziqi.mistar.core.measure.geometry.SurfaceLock
import io.github.arroziqi.mistar.core.measure.geometry.TrackingGuard
import io.github.arroziqi.mistar.core.measure.model.Vec3
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentLinkedQueue
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs

/**
 * The per-frame measuring loop, run on the GL thread by a [GLSurfaceView].
 *
 * Each frame it:
 * 1. updates the ARCore session and draws the camera image;
 * 2. applies queued commands (add/remove pins) — anchors may only be touched here;
 * 3. hit-tests the screen centre to learn the surface height ([SurfaceLock]);
 * 4. casts the centre ray itself and solves the aiming point under the current
 *    [ReticleConstraint] (surface plane, area plane, or height pole);
 * 5. projects pins, reticle and guide to screen pixels and publishes an [ArFrameState].
 *
 * All the arithmetic lives in `:core:measure` and is unit tested; this class is the thin, ARCore
 * specific glue around it.
 */
class MeasureEngine(
    private val controller: ArSessionController,
) : GLSurfaceView.Renderer, MeasureSession {

    /** Supplied by the view: the display rotation as a [Surface] constant. */
    @Volatile
    var displayRotation: () -> Int = { Surface.ROTATION_0 }

    private val state = MutableStateFlow(ArFrameState())
    override val frames: StateFlow<ArFrameState> = state.asStateFlow()

    private val commands = ConcurrentLinkedQueue<Command>()

    @Volatile
    private var constraint: ReticleConstraint = ReticleConstraint.Free

    // --- Render-thread state. Never touched from other threads. ---
    private val background = CameraBackgroundRenderer()
    private val surfaceLock = SurfaceLock()
    private val trackingGuard = TrackingGuard()
    private val pins = LinkedHashMap<Long, PinRecord>()
    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private var viewportWidth = 0
    private var viewportHeight = 0
    private var displayChanged = false
    private var boundSession: Session? = null
    private var trackerResets = 0

    override fun setConstraint(constraint: ReticleConstraint) {
        this.constraint = constraint
    }

    override fun addPin(id: Long, position: Vec3) {
        commands += Command.AddPin(id, position)
    }

    override fun removePin(id: Long) {
        commands += Command.RemovePin(id)
    }

    override fun clearPins() {
        commands += Command.ClearPins
    }

    override fun resetSurface() {
        commands += Command.ResetSurface
    }

    // ---------------------------------------------------------------- GLSurfaceView.Renderer

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        background.create()
        // A new GL context means a new texture: the session must be told again.
        boundSession = null
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        viewportWidth = width
        viewportHeight = height
        displayChanged = true
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        val session = controller.session ?: return
        if (viewportWidth == 0 || viewportHeight == 0) return

        if (session !== boundSession) {
            session.setCameraTextureName(background.textureId)
            boundSession = session
            displayChanged = true
        }
        if (displayChanged) {
            session.setDisplayGeometry(displayRotation(), viewportWidth, viewportHeight)
            displayChanged = false
        }

        val frame = try {
            session.update()
        } catch (e: CameraNotAvailableException) {
            state.value = state.value.copy(tracking = TrackingStatus.CameraUnavailable, reticle = null)
            return
        } catch (e: SessionPausedException) {
            return
        }

        background.draw(frame)
        applyCommands(session)
        measure(frame)
    }

    // ---------------------------------------------------------------- measuring

    private fun measure(frame: Frame) {
        val camera = frame.camera
        val cameraPose = camera.pose
        val cameraPosition = Vec3(cameraPose.tx(), cameraPose.ty(), cameraPose.tz())
        val tracking = camera.trackingState == TrackingState.TRACKING

        if (trackingGuard.onFrame(tracking, cameraPosition)) {
            // The world moved under us: the surface height belongs to the old world.
            surfaceLock.release()
            trackerResets += 1
        }
        val viewport = Viewport(viewportWidth, viewportHeight)

        if (!tracking) {
            state.value = state.value.copy(
                tracking = limitedStatus(camera.trackingFailureReason),
                reticle = null,
                viewport = viewport,
                trackerResets = trackerResets,
            )
            return
        }

        camera.getProjectionMatrix(projection, 0, NEAR_CLIP_METERS, FAR_CLIP_METERS)
        camera.getViewMatrix(view, 0)
        val projector = Projector(Mat4.multiply(projection, view), viewportWidth, viewportHeight)

        surfaceLock.onTrackedFrame(cameraPosition.y)
        val planeHit = learnSurfaceAtCenter(frame, cameraPosition.y)
        val currentConstraint = constraint
        val reticleWorld = projector.centerRay()?.let { solveReticle(it, planeHit, currentConstraint) }
            ?.takeIf { it.first.distanceTo(cameraPosition) <= MAX_REACH_METERS }

        val reticle = reticleWorld?.let { (world, kind) ->
            projector.project(world)?.let { Reticle(world, it, kind) }
        }
        val pinProjections = pins.map { (id, record) ->
            val world = record.refresh()
            PinProjection(id, world, projector.project(world))
        }
        val guide = (currentConstraint as? ReticleConstraint.VerticalLine)?.let { line ->
            val bottom = projector.project(line.base)
            val top = projector.project(line.base + Vec3.Up * GUIDE_HEIGHT_METERS)
            if (bottom != null && top != null) GuideLine(bottom, top) else null
        }

        state.value = ArFrameState(
            tracking = TrackingStatus.Tracking,
            surface = surfaceLock.level?.let { SurfaceStatus.Ready(it) }
                ?: SurfaceStatus.Searching(surfaceLock.searchProgress),
            reticle = reticle,
            pins = pinProjections,
            guide = guide,
            viewport = viewport,
            trackerResets = trackerResets,
        )
    }

    /**
     * Hit-tests the screen centre, feeds what it finds to the [SurfaceLock] and returns the point
     * on a detected horizontal plane, if there is one.
     */
    private fun learnSurfaceAtCenter(frame: Frame, cameraY: Float): Vec3? {
        var pointY: Float? = null
        for (hit in frame.hitTest(viewportWidth / 2f, viewportHeight / 2f)) {
            when (val trackable = hit.trackable) {
                is Plane -> if (
                    trackable.type == Plane.Type.HORIZONTAL_UPWARD_FACING &&
                    trackable.trackingState == TrackingState.TRACKING &&
                    trackable.isPoseInPolygon(hit.hitPose)
                ) {
                    val pose = hit.hitPose
                    surfaceLock.offerPlane(pose.ty(), cameraY, trackable.extentX * trackable.extentZ)
                    return Vec3(pose.tx(), pose.ty(), pose.tz())
                }

                is Point -> if (pointY == null) pointY = hit.hitPose.ty()
            }
        }
        pointY?.let { surfaceLock.offerPoint(it, cameraY) }
        return null
    }

    private fun solveReticle(ray: Ray, planeHit: Vec3?, constraint: ReticleConstraint): Pair<Vec3, ReticleKind>? =
        when (constraint) {
            is ReticleConstraint.VerticalLine ->
                ray.closestPointOnVerticalLine(constraint.base)
                    ?.takeIf { it.y >= constraint.base.y }
                    ?.let { it to ReticleKind.ON_VERTICAL_GUIDE }

            is ReticleConstraint.HorizontalPlane ->
                if (planeHit != null && abs(planeHit.y - constraint.y) < SAME_PLANE_METERS) {
                    planeHit to ReticleKind.ON_DETECTED_PLANE
                } else {
                    ray.intersectHorizontalPlane(constraint.y)?.let { it to ReticleKind.ON_SURFACE }
                }

            ReticleConstraint.Free ->
                planeHit?.let { it to ReticleKind.ON_DETECTED_PLANE }
                    ?: surfaceLock.level?.let { level ->
                        ray.intersectHorizontalPlane(level.y)?.let { it to ReticleKind.ON_SURFACE }
                    }
        }

    // ---------------------------------------------------------------- commands

    private fun applyCommands(session: Session) {
        while (true) {
            when (val command = commands.poll() ?: return) {
                is Command.AddPin -> pins[command.id] = PinRecord(
                    anchor = runCatching {
                        session.createAnchor(Pose.makeTranslation(command.position.x, command.position.y, command.position.z))
                    }.onFailure { Log.w(TAG, "Pin ${command.id} kept unanchored", it) }.getOrNull(),
                    lastKnown = command.position,
                )

                is Command.RemovePin -> pins.remove(command.id)?.anchor?.detach()
                Command.ClearPins -> {
                    pins.values.forEach { it.anchor?.detach() }
                    pins.clear()
                }

                Command.ResetSurface -> surfaceLock.reset()
            }
        }
    }

    private fun limitedStatus(reason: TrackingFailureReason): TrackingStatus = when (reason) {
        TrackingFailureReason.NONE -> TrackingStatus.Initializing
        TrackingFailureReason.EXCESSIVE_MOTION -> TrackingStatus.Limited(LimitReason.EXCESSIVE_MOTION)
        TrackingFailureReason.INSUFFICIENT_LIGHT -> TrackingStatus.Limited(LimitReason.INSUFFICIENT_LIGHT)
        TrackingFailureReason.INSUFFICIENT_FEATURES -> TrackingStatus.Limited(LimitReason.INSUFFICIENT_FEATURES)
        TrackingFailureReason.CAMERA_UNAVAILABLE -> TrackingStatus.CameraUnavailable
        else -> TrackingStatus.Limited(LimitReason.OTHER)
    }

    /** A pin's anchor, plus the last position it reported while tracked. */
    private class PinRecord(val anchor: Anchor?, var lastKnown: Vec3) {
        fun refresh(): Vec3 {
            val a = anchor ?: return lastKnown
            if (a.trackingState == TrackingState.TRACKING) {
                val pose = a.pose
                lastKnown = Vec3(pose.tx(), pose.ty(), pose.tz())
            }
            return lastKnown
        }
    }

    private sealed interface Command {
        data class AddPin(val id: Long, val position: Vec3) : Command
        data class RemovePin(val id: Long) : Command
        data object ClearPins : Command
        data object ResetSurface : Command
    }

    private companion object {
        const val TAG = "MeasureEngine"
        const val NEAR_CLIP_METERS = 0.05f
        const val FAR_CLIP_METERS = 100f

        /** Beyond this, phone AR is guessing; the reticle hides rather than showing a fake number. */
        const val MAX_REACH_METERS = 8f

        /** A detected plane within this of the area's plane is the same surface. */
        const val SAME_PLANE_METERS = 0.03f

        /** How tall the height guide is drawn. */
        const val GUIDE_HEIGHT_METERS = 3f
    }
}
