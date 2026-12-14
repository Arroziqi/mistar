package io.github.arroziqi.mistar.core.ar.render

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Turns 2D shapes in screen pixels into triangles (x, y pairs, three vertices per triangle).
 *
 * Pure arithmetic, reused every frame, so it allocates nothing once its buffer is large enough.
 */
internal class Tessellator {

    var data = FloatArray(4096)
        private set
    var size = 0
        private set

    val vertexCount get() = size / 2

    fun clear() {
        size = 0
    }

    fun line(x0: Float, y0: Float, x1: Float, y1: Float, width: Float) {
        val len = hypot(x1 - x0, y1 - y0)
        if (len < 1e-3f) return
        val nx = -(y1 - y0) / len * width / 2f
        val ny = (x1 - x0) / len * width / 2f
        quad(x0 + nx, y0 + ny, x1 + nx, y1 + ny, x1 - nx, y1 - ny, x0 - nx, y0 - ny)
    }

    /** A line with round ends. */
    fun roundLine(x0: Float, y0: Float, x1: Float, y1: Float, width: Float) {
        line(x0, y0, x1, y1, width)
        disc(x0, y0, width / 2f, 12)
        disc(x1, y1, width / 2f, 12)
    }

    fun dashedLine(x0: Float, y0: Float, x1: Float, y1: Float, width: Float, dash: Float, gap: Float) {
        val len = hypot(x1 - x0, y1 - y0)
        if (len < 1e-3f) return
        val ux = (x1 - x0) / len
        val uy = (y1 - y0) / len
        var t = 0f
        while (t < len) {
            val end = min(t + dash, len)
            line(x0 + ux * t, y0 + uy * t, x0 + ux * end, y0 + uy * end, width)
            t = end + gap
        }
    }

    fun disc(cx: Float, cy: Float, r: Float, segments: Int = 32) {
        for (i in 0 until segments) {
            val a0 = (2 * PI * i / segments).toFloat()
            val a1 = (2 * PI * (i + 1) / segments).toFloat()
            add(cx, cy)
            add(cx + r * cos(a0), cy + r * sin(a0))
            add(cx + r * cos(a1), cy + r * sin(a1))
        }
    }

    /** A ring of [width] centred on radius [r]; dashed when [dashes] > 0. */
    fun ring(cx: Float, cy: Float, r: Float, width: Float, segments: Int = 48, dashes: Int = 0) {
        val inner = max(0f, r - width / 2f)
        val outer = r + width / 2f
        for (i in 0 until segments) {
            // With dashes, draw only the first half of each dash period.
            if (dashes > 0 && (i * dashes * 2 / segments) % 2 == 1) continue
            val a0 = (2 * PI * i / segments).toFloat()
            val a1 = (2 * PI * (i + 1) / segments).toFloat()
            quad(
                cx + inner * cos(a0), cy + inner * sin(a0),
                cx + outer * cos(a0), cy + outer * sin(a0),
                cx + outer * cos(a1), cy + outer * sin(a1),
                cx + inner * cos(a1), cy + inner * sin(a1),
            )
        }
    }

    /** A triangle fan from the first vertex. Correct for concave outlines only with the stencil pass. */
    fun fan(xs: FloatArray, ys: FloatArray) {
        for (i in 1 until xs.size - 1) {
            add(xs[0], ys[0])
            add(xs[i], ys[i])
            add(xs[i + 1], ys[i + 1])
        }
    }

    fun rect(left: Float, top: Float, right: Float, bottom: Float) {
        quad(left, top, right, top, right, bottom, left, bottom)
    }

    private fun quad(ax: Float, ay: Float, bx: Float, by: Float, cx: Float, cy: Float, dx: Float, dy: Float) {
        add(ax, ay); add(bx, by); add(cx, cy)
        add(ax, ay); add(cx, cy); add(dx, dy)
    }

    private fun add(x: Float, y: Float) {
        if (size + 2 > data.size) data = data.copyOf(data.size * 2)
        data[size++] = x
        data[size++] = y
    }
}
