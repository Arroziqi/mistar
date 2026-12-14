package io.github.arroziqi.mistar.core.ar

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.util.Log
import android.view.Surface
import com.google.ar.core.Anchor
import com.google.ar.core.Frame
import com.google.ar.core.HitResult
import com.google.ar.core.Plane
import com.google.ar.core.Point
import com.google.ar.core.Pose
import com.google.ar.core.Session
import com.google.ar.core.Trackable
import com.google.ar.core.TrackingFailureReason
import com.google.ar.core.TrackingState
import com.google.ar.core.exceptions.CameraNotAvailableException
import com.google.ar.core.exceptions.SessionPausedException
import io.github.arroziqi.mistar.core.ar.render.CameraBackgroundRenderer
import io.github.arroziqi.mistar.core.ar.render.LensDraw
import io.github.arroziqi.mistar.core.ar.render.OverlayRenderer
import io.github.arroziqi.mistar.core.ar.render.OverlayStyle
import io.github.arroziqi.mistar.core.measure.draft.Draft
import io.github.arroziqi.mistar.core.measure.geometry.Aim
import io.github.arroziqi.mistar.core.measure.geometry.AimSolver
import io.github.arroziqi.mistar.core.measure.geometry.Mat4
import io.github.arroziqi.mistar.core.measure.geometry.Projector
import io.github.arroziqi.mistar.core.measure.geometry.Ray
import io.github.arroziqi.mistar.core.measure.geometry.SurfaceHit
import io.github.arroziqi.mistar.core.measure.geometry.TrackingGuard
import io.github.arroziqi.mistar.core.measure.model.MeasureMode
import io.github.arroziqi.mistar.core.measure.model.Vec3
import io.github.arroziqi.mistar.core.measure.overlay.OverlayLayout
import io.github.arroziqi.mistar.core.measure.units.LengthUnit
import io.github.arroziqi.mistar.core.measure.units.MeasureFormatter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs

/**
 * The per-frame measuring loop, run on the GL thread by a [GLSurfaceView].
 *
 * Each frame it:
 * 1. updates the ARCore session and draws the camera image;
 * 2. hit-tests the screen centre and lets [AimSolver] pick the point under the lens: a detected
 *    plane, else a feature point, else the plane aimed at last, extended past its edge;
 * 3. keeps one ARCore anchor per pin, attached to the plane or point the pin was placed on, and
 *    moves each pin to where its anchor is now;
 * 4. projects the pins with this frame's matrices and draws them over the image;
 * 5. publishes an [ArFrameState] for the UI, including the anchors' pin positions.
 *
 * Anchors matter: ARCore keeps correcting its map while the phone moves, and an anchor attached to
 * a trackable is moved with every correction, so the pin stays on the spot it was placed on.
 *
 * The decisions live in `:core:measure` ([AimSolver], [OverlayLayout], [TrackingGuard]) and are
 * unit tested; this class is the ARCore and OpenGL glue around them.
 */
class MeasureEngine(
    private val controller: ArSessionController,
    private val style: OverlayStyle = OverlayStyle(),
) : GLSurfaceView.Renderer, MeasureSession {

    /** Supplied by the view: the display rotation as a [Surface] constant. */
    @Volatile
    var displayRotation: () -> Int = { Surface.ROTATION_0 }

    /** Supplied by the view: pixels per dp, for line widths and text. */
    @Volatile
    var density: Float = 1f

    private val state = MutableStateFlow(ArFrameState())
    override val frames: StateFlow<ArFrameState> = state.asStateFlow()

    private class Scene(val draft: Draft, val formatter: MeasureFormatter)

    @Volatile
    private var scene = Scene(Draft(MeasureMode.DISTANCE), MeasureFormatter(LengthUnit.CENTIMETER))

    @Volatile
    private var constraint: ReticleConstraint = ReticleConstraint.Free

    @Volatile
    private var resetSurfaceRequested = false

    // --- Render-thread state. Never touched from other threads. ---
    private val background = CameraBackgroundRenderer()
    private val overlay = OverlayRenderer()
    private val aimSolver = AimSolver()
    private val trackingGuard = TrackingGuard()
    private val projection = FloatArray(16)
    private val view = FloatArray(16)
    private var viewportWidth = 0
    private var viewportHeight = 0
    private var displayChanged = false
    private var boundSession: Session? = null
    private var trackerResets = 0
    private var lastDiagnosticsNs = 0L

    /** One anchor per pin id. */
    private val anchors = HashMap<Long, Anchor>()

    /** What the lens was on in the last frame, so a new pin can be attached to it. */
    private var aimedTrackable: Trackable? = null
    private var aimedPoint: Vec3? = null

    override fun setScene(draft: Draft, formatter: MeasureFormatter) {
        scene = Scene(draft, formatter)
    }

    override fun setConstraint(constraint: ReticleConstraint) {
        this.constraint = constraint
    }

    override fun resetSurface() {
        resetSurfaceRequested = true
    }

    // ---------------------------------------------------------------- GLSurfaceView.Renderer

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        background.create()
        overlay.create()
        // A new GL context means a new camera texture: the session must be told again.
        boundSession = null
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        viewportWidth = width
        viewportHeight = height
        displayChanged = true
    }

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT or GLES20.GL_STENCIL_BUFFER_BIT)
        val session = controller.session ?: return
        if (viewportWidth == 0 || viewportHeight == 0) return

        if (session !== boundSession) {
            if (boundSession != null) forgetAnchors()
            session.setCameraTextureName(background.textureId)
            boundSession = session
            displayChanged = true
            val camera = session.cameraConfig
            Log.i(TAG, "camera config: image=${camera.imageSize} texture=${camera.textureSize} fps=${camera.fpsRange}")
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

        if (resetSurfaceRequested) {
            resetSurfaceRequested = false
            aimSolver.reset()
        }

        background.draw(frame)
        measureAndDraw(session, frame)
    }

    // ---------------------------------------------------------------- measuring

    private fun measureAndDraw(session: Session, frame: Frame) {
        val camera = frame.camera
        val cameraPose = camera.pose
        val cameraPosition = Vec3(cameraPose.tx(), cameraPose.ty(), cameraPose.tz())
        val tracking = camera.trackingState == TrackingState.TRACKING

        if (trackingGuard.onFrame(tracking, cameraPosition)) {
            // ARCore relocalised: everything measured belongs to a world that is gone.
            aimSolver.reset()
            trackerResets += 1
            Log.w(TAG, "tracking jump at $cameraPosition: measurement cleared")
        }
        val viewport = Viewport(viewportWidth, viewportHeight)

        if (!tracking) {
            aimedTrackable = null
            aimedPoint = null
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

        // Pins first: a new pin is anchored on what the lens was on when it was placed.
        val current = scene
        val pinPositions = followAnchors(session, current.draft)
        val draft = current.draft.withPinPositions(pinPositions)

        val ray = projector.centerRay()
        val hits = frame.hitTest(viewportWidth / 2f, viewportHeight / 2f)
        val currentConstraint = constraint
        val aim = ray?.let { solveAim(it, hits, currentConstraint) }
        val reticle = aim?.let { (world, kind) -> projector.project(world)?.let { Reticle(world, it, kind) } }

        val layout = OverlayLayout.build(draft, reticle?.world, current.formatter, projector::project)
        val guide = (currentConstraint as? ReticleConstraint.VerticalLine)?.let { line ->
            val bottom = projector.project(line.base)
            val top = projector.project(line.base + Vec3.Up * GUIDE_HEIGHT_METERS)
            if (bottom != null && top != null) bottom to top else null
        }
        overlay.draw(
            layout = layout,
            lens = LensDraw(reticle?.screen, reticle?.kind ?: ReticleKind.ON_SURFACE, layout.snapsToClose),
            guide = guide,
            width = viewportWidth,
            height = viewportHeight,
            style = style,
            density = density,
        )

        logDiagnostics(frame, cameraPosition, hits, reticle, draft)

        state.value = ArFrameState(
            tracking = TrackingStatus.Tracking,
            surface = if (aimSolver.hasSurface) SurfaceStatus.Ready else SurfaceStatus.Searching,
            reticle = reticle,
            viewport = viewport,
            trackerResets = trackerResets,
            pinPositions = pinPositions,
        )
    }

    /** The aiming point under [constraint]; remembers which trackable it is on. */
    private fun solveAim(ray: Ray, hits: List<HitResult>, constraint: ReticleConstraint): Pair<Vec3, ReticleKind>? {
        val usable = hits.mapNotNull { hit -> surfaceHitOf(hit)?.let { it to hit.trackable } }
        var trackable: Trackable? = null

        val result: Pair<Vec3, ReticleKind>? = when (constraint) {
            ReticleConstraint.Free -> aimSolver.solve(ray, usable.map { it.first })?.let { aim ->
                if (aim.source != Aim.Source.EXTENDED_PLANE) {
                    trackable = usable.firstOrNull { it.first.point == aim.point }?.second
                }
                val kind = if (aim.source == Aim.Source.PLANE) ReticleKind.ON_DETECTED_PLANE else ReticleKind.ON_SURFACE
                aim.point to kind
            }

            is ReticleConstraint.HorizontalPlane -> {
                // Every corner of an area stays in the plane of the first one.
                val onSamePlane = usable.firstOrNull { (hit, _) ->
                    hit.kind == SurfaceHit.Kind.PLANE && abs(hit.point.y - constraint.y) < SAME_PLANE_METERS
                }
                if (onSamePlane != null) {
                    trackable = onSamePlane.second
                    onSamePlane.first.point to ReticleKind.ON_DETECTED_PLANE
                } else {
                    ray.intersectHorizontalPlane(constraint.y)?.let { it to ReticleKind.ON_SURFACE }
                }
            }

            is ReticleConstraint.VerticalLine ->
                ray.closestPointOnVerticalLine(constraint.base)
                    ?.takeIf { it.y >= constraint.base.y }
                    ?.let { it to ReticleKind.ON_VERTICAL_GUIDE }
        }
        val inReach = result?.takeIf { it.first.distanceTo(ray.origin) in MIN_REACH_METERS..MAX_REACH_METERS }
        aimedPoint = inReach?.first
        aimedTrackable = if (inReach != null) trackable else null
        return inReach
    }

    /** A hit worth aiming at, as plain data; null for anything else. */
    private fun surfaceHitOf(hit: HitResult): SurfaceHit? {
        val pose = hit.hitPose
        val point = Vec3(pose.tx(), pose.ty(), pose.tz())
        return when (val trackable = hit.trackable) {
            is Plane -> if (
                trackable.trackingState == TrackingState.TRACKING &&
                trackable.type == Plane.Type.HORIZONTAL_UPWARD_FACING &&
                trackable.subsumedBy == null &&
                trackable.isPoseInPolygon(pose)
            ) SurfaceHit(point, SurfaceHit.Kind.PLANE) else null

            is Point -> if (
                trackable.trackingState == TrackingState.TRACKING &&
                trackable.orientationMode == Point.OrientationMode.ESTIMATED_SURFACE_NORMAL
            ) SurfaceHit(point, SurfaceHit.Kind.FEATURE_POINT) else null

            else -> null
        }
    }

    /**
     * Keeps one anchor per pin of [draft]: a new pin gets an anchor on the trackable the lens was
     * on when it was placed (or a free anchor), a removed pin releases its anchor. Returns where
     * each tracked anchor is now, by pin id.
     */
    private fun followAnchors(session: Session, draft: Draft): Map<Long, Vec3> {
        if (anchors.isNotEmpty()) {
            val ids = draft.pins.mapTo(HashSet()) { it.id }
            anchors.keys.filter { it !in ids }.forEach { id -> anchors.remove(id)?.detach() }
        }
        if (draft.pins.isEmpty()) return emptyMap()

        val positions = HashMap<Long, Vec3>(draft.pins.size)
        for (pin in draft.pins) {
            val anchor = anchors[pin.id]
                ?: createAnchor(session, pin.position)?.also { anchors[pin.id] = it }
                ?: continue
            if (anchor.trackingState == TrackingState.TRACKING) {
                val pose = anchor.pose
                positions[pin.id] = Vec3(pose.tx(), pose.ty(), pose.tz())
            }
        }
        return positions
    }

    private fun createAnchor(session: Session, at: Vec3): Anchor? {
        val pose = Pose.makeTranslation(at.x, at.y, at.z)
        val trackable = aimedTrackable
        val aimed = aimedPoint
        val onTrackable = if (trackable != null && aimed != null && aimed.distanceTo(at) < ATTACH_TOLERANCE_METERS) {
            runCatching { trackable.createAnchor(pose) }.getOrNull()
        } else {
            null
        }
        return onTrackable ?: runCatching { session.createAnchor(pose) }.getOrNull()
    }

    private fun forgetAnchors() {
        anchors.values.forEach { runCatching { it.detach() } }
        anchors.clear()
    }

    /**
     * Once a second, what ARCore offers and what the engine made of it. Off by default; turn it on
     * with `adb shell setprop log.tag.MistarAR DEBUG` and read it with `adb logcat -s MistarAR`.
     */
    private fun logDiagnostics(frame: Frame, camera: Vec3, hits: List<HitResult>, reticle: Reticle?, draft: Draft) {
        if (!Log.isLoggable(TAG, Log.DEBUG)) return
        val now = frame.timestamp
        if (now - lastDiagnosticsNs < 1_000_000_000L) return
        lastDiagnosticsNs = now
        val cloud = frame.acquirePointCloud().use { it.points.remaining() / 4 }
        Log.d(
            TAG,
            "cam=(%.2f,%.2f,%.2f) cloud=%d hits[plane=%d point=%d] lastPlaneY=%s reticle=%s dist=%s pins=%s".format(
                camera.x, camera.y, camera.z, cloud,
                hits.count { it.trackable is Plane }, hits.count { it.trackable is Point },
                aimSolver.lastPlaneY?.let { "%.2f".format(it) },
                reticle?.kind,
                reticle?.let { "%.2f".format(it.world.distanceTo(camera)) },
                draft.pins.joinToString(prefix = "[", postfix = "]") {
                    "(%.2f,%.2f,%.2f)".format(it.position.x, it.position.y, it.position.z)
                },
            ),
        )
    }

    private fun limitedStatus(reason: TrackingFailureReason): TrackingStatus = when (reason) {
        TrackingFailureReason.NONE -> TrackingStatus.Initializing
        TrackingFailureReason.EXCESSIVE_MOTION -> TrackingStatus.Limited(LimitReason.EXCESSIVE_MOTION)
        TrackingFailureReason.INSUFFICIENT_LIGHT -> TrackingStatus.Limited(LimitReason.INSUFFICIENT_LIGHT)
        TrackingFailureReason.INSUFFICIENT_FEATURES -> TrackingStatus.Limited(LimitReason.INSUFFICIENT_FEATURES)
        TrackingFailureReason.CAMERA_UNAVAILABLE -> TrackingStatus.CameraUnavailable
        else -> TrackingStatus.Limited(LimitReason.OTHER)
    }

    private companion object {
        const val TAG = "MistarAR"
        const val NEAR_CLIP_METERS = 0.05f
        const val FAR_CLIP_METERS = 100f

        /** Matches [AimSolver.Config]: closer is a misread, farther is beyond phone AR accuracy. */
        const val MIN_REACH_METERS = 0.08f
        const val MAX_REACH_METERS = 8f

        /** A detected plane within this of the area's plane is the same surface. */
        const val SAME_PLANE_METERS = 0.03f

        /** A new pin this close to last frame's aim is attached to the trackable it was on. */
        const val ATTACH_TOLERANCE_METERS = 0.05f

        /** How tall the height guide is drawn. */
        const val GUIDE_HEIGHT_METERS = 3f
    }
}
