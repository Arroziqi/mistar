package io.github.arroziqi.mistar.core.ar

import android.annotation.SuppressLint
import android.content.Context
import android.opengl.GLSurfaceView
import android.os.Build
import android.view.Surface
import android.view.WindowManager

/** The GL view that hosts [MeasureEngine]. One per screen; the engine outlives it. */
@SuppressLint("ViewConstructor")
class MeasureSurfaceView(context: Context, engine: MeasureEngine) : GLSurfaceView(context) {

    init {
        preserveEGLContextOnPause = true
        setEGLContextClientVersion(2)
        setEGLConfigChooser(8, 8, 8, 8, 16, 0)
        engine.displayRotation = ::currentRotation
        setRenderer(engine)
        renderMode = RENDERMODE_CONTINUOUSLY
        setWillNotDraw(false)
    }

    @Suppress("DEPRECATION")
    private fun currentRotation(): Int = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> display?.rotation ?: Surface.ROTATION_0
        else -> (context.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay.rotation
    }
}
