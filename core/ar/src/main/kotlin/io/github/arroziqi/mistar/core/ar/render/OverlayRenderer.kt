package io.github.arroziqi.mistar.core.ar.render

import android.graphics.Color
import android.opengl.GLES20
import io.github.arroziqi.mistar.core.ar.ReticleKind
import io.github.arroziqi.mistar.core.measure.geometry.ScreenPoint
import io.github.arroziqi.mistar.core.measure.overlay.OverlayLayout
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer

/** The aiming lens for one frame; null position means "no target". */
internal data class LensDraw(val at: ScreenPoint?, val kind: ReticleKind, val snapsToClose: Boolean)

/**
 * Draws the measurement overlay with OpenGL, in the same frame as the camera image.
 *
 * Everything is 2D: positions arrive in screen pixels, already projected with this frame's camera
 * matrices, and are tessellated into triangles on the CPU. Two tiny shaders do the rest: one fills
 * with a flat colour, one draws label textures. Area fills use a stencil pass so concave outlines
 * (an L-shaped room) fill correctly.
 */
internal class OverlayRenderer {

    private val tess = Tessellator()
    private val labels = LabelTextures()
    private var vertices: FloatBuffer = allocate(4096)

    private var solidProgram = 0
    private var solidPosition = 0
    private var solidViewport = 0
    private var solidColor = 0

    private var textureProgram = 0
    private var texturePosition = 0
    private var textureUv = 0
    private var textureViewport = 0
    private var textureSampler = 0
    private val labelQuad: FloatBuffer = allocate(16)

    fun create() {
        solidProgram = ShaderProgram.link(SOLID_VERTEX, SOLID_FRAGMENT)
        solidPosition = GLES20.glGetAttribLocation(solidProgram, "a_Position")
        solidViewport = GLES20.glGetUniformLocation(solidProgram, "u_Viewport")
        solidColor = GLES20.glGetUniformLocation(solidProgram, "u_Color")

        textureProgram = ShaderProgram.link(TEXTURE_VERTEX, TEXTURE_FRAGMENT)
        texturePosition = GLES20.glGetAttribLocation(textureProgram, "a_Position")
        textureUv = GLES20.glGetAttribLocation(textureProgram, "a_Uv")
        textureViewport = GLES20.glGetUniformLocation(textureProgram, "u_Viewport")
        textureSampler = GLES20.glGetUniformLocation(textureProgram, "u_Texture")

        // A new context lost every texture.
        labels.reset()
    }

    fun draw(
        layout: OverlayLayout,
        lens: LensDraw,
        guide: Pair<ScreenPoint, ScreenPoint>?,
        width: Int,
        height: Int,
        style: OverlayStyle,
        density: Float,
    ) {
        if (solidProgram == 0 || textureProgram == 0) return
        val dp = density
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glEnable(GLES20.GL_BLEND)

        // Area fill.
        if (layout.fill.size >= 3) {
            fillPolygon(layout.fill, withAlpha(style.secondary, 0.16f), width, height)
        }

        // Height guide.
        guide?.let { (bottom, top) ->
            tess.clear()
            tess.dashedLine(bottom.x, bottom.y, top.x, top.y, 2 * dp, 6 * dp, 6 * dp)
            solid(withAlpha(style.secondary, 0.8f), width, height)
        }

        // Segments: a dark halo under every line keeps it visible on bright floors.
        tess.clear()
        layout.segments.forEach { tess.roundLine(it.start.x, it.start.y, it.end.x, it.end.y, style.haloWidthDp * dp) }
        solid(style.halo, width, height)
        tess.clear()
        layout.segments.filter { !it.live }.forEach {
            tess.roundLine(it.start.x, it.start.y, it.end.x, it.end.y, style.lineWidthDp * dp)
        }
        solid(style.accent, width, height)
        tess.clear()
        layout.segments.filter { it.live }.forEach {
            tess.dashedLine(it.start.x, it.start.y, it.end.x, it.end.y, style.lineWidthDp * dp, 10 * dp, 7 * dp)
        }
        solid(style.paper, width, height)

        // Pins.
        layout.pins.forEach { pin ->
            val r = (if (pin.highlighted) style.highlightedPinRadiusDp else style.pinRadiusDp) * dp
            tess.clear(); tess.disc(pin.at.x, pin.at.y, r + 2 * dp); solid(style.halo, width, height)
            tess.clear(); tess.ring(pin.at.x, pin.at.y, r, 3 * dp); solid(style.accent, width, height)
            tess.clear(); tess.disc(pin.at.x, pin.at.y, 3.5f * dp); solid(style.paper, width, height)
        }

        // Labels at segment midpoints.
        layout.segments.forEach { segment ->
            if (segment.label.isEmpty()) return@forEach
            val label = labels.get(segment.label, segment.live, style, density)
            val cx = (segment.start.x + segment.end.x) / 2f
            val cy = (segment.start.y + segment.end.y) / 2f
            drawLabel(label, cx, cy, width, height)
        }

        drawLens(lens, style, dp, width, height)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun drawLens(lens: LensDraw, style: OverlayStyle, dp: Float, width: Int, height: Int) {
        val at = lens.at
        if (at == null) {
            // No target: a faint cross in the middle of the screen.
            val cx = width / 2f
            val cy = height / 2f
            val arm = 10 * dp
            tess.clear()
            tess.line(cx - arm, cy, cx + arm, cy, 2 * dp)
            tess.line(cx, cy - arm, cx, cy + arm, 2 * dp)
            solid(withAlpha(style.paper, 0.5f), width, height)
            return
        }
        val r = style.lensRadiusDp * dp
        val color = if (lens.kind == ReticleKind.ON_VERTICAL_GUIDE) style.secondary else style.paper
        if (lens.snapsToClose) {
            tess.clear(); tess.disc(at.x, at.y, r); solid(withAlpha(style.accent, 0.35f), width, height)
        }
        tess.clear(); tess.ring(at.x, at.y, r, 5 * dp); solid(withAlpha(Color.BLACK, 0.25f), width, height)
        tess.clear()
        tess.ring(at.x, at.y, r, 2 * dp, dashes = if (lens.kind == ReticleKind.ON_SURFACE) 12 else 0)
        val tick = 7 * dp
        for ((dx, dy) in TICKS) {
            tess.roundLine(at.x + dx * (r - tick / 2), at.y + dy * (r - tick / 2), at.x + dx * (r + tick / 2), at.y + dy * (r + tick / 2), 2 * dp)
        }
        solid(color, width, height)
        tess.clear(); tess.disc(at.x, at.y, 3 * dp); solid(style.accent, width, height)
    }

    /** Stencil-and-cover: odd overlaps of the fan mark the inside of any simple polygon. */
    private fun fillPolygon(points: List<ScreenPoint>, color: Int, width: Int, height: Int) {
        tess.clear()
        tess.fan(FloatArray(points.size) { points[it].x }, FloatArray(points.size) { points[it].y })

        GLES20.glEnable(GLES20.GL_STENCIL_TEST)
        GLES20.glClearStencil(0)
        GLES20.glClear(GLES20.GL_STENCIL_BUFFER_BIT)
        GLES20.glColorMask(false, false, false, false)
        GLES20.glStencilFunc(GLES20.GL_ALWAYS, 0, 1)
        GLES20.glStencilOp(GLES20.GL_KEEP, GLES20.GL_KEEP, GLES20.GL_INVERT)
        solid(color, width, height)

        GLES20.glColorMask(true, true, true, true)
        // Draw where the stencil is odd, and zero it so overlapping triangles blend only once.
        GLES20.glStencilFunc(GLES20.GL_EQUAL, 1, 1)
        GLES20.glStencilOp(GLES20.GL_KEEP, GLES20.GL_KEEP, GLES20.GL_ZERO)
        solid(color, width, height)
        GLES20.glDisable(GLES20.GL_STENCIL_TEST)
    }

    /** Draws everything tessellated so far in one flat colour. */
    private fun solid(argb: Int, width: Int, height: Int) {
        if (tess.size == 0) return
        if (vertices.capacity() < tess.size) vertices = allocate(tess.data.size)
        vertices.clear()
        vertices.put(tess.data, 0, tess.size)
        vertices.position(0)

        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glUseProgram(solidProgram)
        GLES20.glUniform2f(solidViewport, width.toFloat(), height.toFloat())
        GLES20.glUniform4f(
            solidColor,
            Color.red(argb) / 255f, Color.green(argb) / 255f, Color.blue(argb) / 255f, Color.alpha(argb) / 255f,
        )
        GLES20.glVertexAttribPointer(solidPosition, 2, GLES20.GL_FLOAT, false, 0, vertices)
        GLES20.glEnableVertexAttribArray(solidPosition)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, tess.vertexCount)
        GLES20.glDisableVertexAttribArray(solidPosition)
    }

    private fun drawLabel(label: LabelTextures.Label, cx: Float, cy: Float, width: Int, height: Int) {
        // Whole pixels keep the text crisp.
        val left = kotlin.math.round(cx - label.width / 2f)
        val top = kotlin.math.round(cy - label.height / 2f)
        val right = left + label.width
        val bottom = top + label.height
        labelQuad.clear()
        // x, y, u, v as a triangle strip.
        labelQuad.put(floatArrayOf(left, top, 0f, 0f, right, top, 1f, 0f, left, bottom, 0f, 1f, right, bottom, 1f, 1f))
        labelQuad.position(0)

        // Bitmaps are uploaded with premultiplied alpha.
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glUseProgram(textureProgram)
        GLES20.glUniform2f(textureViewport, width.toFloat(), height.toFloat())
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, label.textureId)
        GLES20.glUniform1i(textureSampler, 0)
        labelQuad.position(0)
        GLES20.glVertexAttribPointer(texturePosition, 2, GLES20.GL_FLOAT, false, 16, labelQuad)
        labelQuad.position(2)
        GLES20.glVertexAttribPointer(textureUv, 2, GLES20.GL_FLOAT, false, 16, labelQuad)
        GLES20.glEnableVertexAttribArray(texturePosition)
        GLES20.glEnableVertexAttribArray(textureUv)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(texturePosition)
        GLES20.glDisableVertexAttribArray(textureUv)
    }

    private companion object {
        val TICKS = listOf(1f to 0f, -1f to 0f, 0f to 1f, 0f to -1f)

        fun withAlpha(argb: Int, alpha: Float): Int = (argb and 0x00FFFFFF) or ((alpha * 255).toInt() shl 24)

        fun allocate(floats: Int): FloatBuffer =
            ByteBuffer.allocateDirect(floats * Float.SIZE_BYTES).order(ByteOrder.nativeOrder()).asFloatBuffer()

        /** Pixel coordinates (origin top-left) to clip space. */
        const val TO_CLIP = """
            vec4 toClip(vec2 p, vec2 viewport) {
                return vec4(p.x / viewport.x * 2.0 - 1.0, 1.0 - p.y / viewport.y * 2.0, 0.0, 1.0);
            }
        """

        const val SOLID_VERTEX = """
            attribute vec2 a_Position;
            uniform vec2 u_Viewport;
            $TO_CLIP
            void main() { gl_Position = toClip(a_Position, u_Viewport); }
        """

        const val SOLID_FRAGMENT = """
            precision mediump float;
            uniform vec4 u_Color;
            void main() { gl_FragColor = u_Color; }
        """

        const val TEXTURE_VERTEX = """
            attribute vec2 a_Position;
            attribute vec2 a_Uv;
            uniform vec2 u_Viewport;
            varying vec2 v_Uv;
            $TO_CLIP
            void main() {
                gl_Position = toClip(a_Position, u_Viewport);
                v_Uv = a_Uv;
            }
        """

        const val TEXTURE_FRAGMENT = """
            precision mediump float;
            uniform sampler2D u_Texture;
            varying vec2 v_Uv;
            void main() { gl_FragColor = texture2D(u_Texture, v_Uv); }
        """
    }
}
