package io.github.arroziqi.mistar.core.measure.geometry

import kotlin.math.abs

/**
 * 4x4 matrix helpers for column-major `FloatArray(16)`, the layout ARCore and OpenGL use.
 *
 * Written here instead of calling `android.opengl.Matrix` so projection and unprojection can be
 * unit tested on a plain JVM.
 */
object Mat4 {

    fun identity(): FloatArray = FloatArray(16).also { m -> for (i in 0 until 4) m[i * 4 + i] = 1f }

    /** `a * b`, column-major. */
    fun multiply(a: FloatArray, b: FloatArray): FloatArray {
        val out = FloatArray(16)
        for (col in 0 until 4) {
            for (row in 0 until 4) {
                var sum = 0f
                for (k in 0 until 4) sum += a[k * 4 + row] * b[col * 4 + k]
                out[col * 4 + row] = sum
            }
        }
        return out
    }

    /** `m * (x, y, z, w)`, returned as a 4-element array. */
    fun transform(m: FloatArray, x: Float, y: Float, z: Float, w: Float = 1f): FloatArray =
        FloatArray(4) { row -> m[row] * x + m[4 + row] * y + m[8 + row] * z + m[12 + row] * w }

    /** The inverse of [m], or null when it is singular. Gauss-Jordan with partial pivoting. */
    fun invert(m: FloatArray): FloatArray? {
        // Work row-major in doubles: a[row][col], augmented with the identity.
        val a = Array(4) { row -> DoubleArray(8) { col -> if (col < 4) m[col * 4 + row].toDouble() else 0.0 } }
        for (i in 0 until 4) a[i][4 + i] = 1.0
        for (col in 0 until 4) {
            val pivot = (col until 4).maxBy { abs(a[it][col]) }
            if (abs(a[pivot][col]) < SINGULAR_EPSILON) return null
            val swap = a[col]; a[col] = a[pivot]; a[pivot] = swap
            val scale = a[col][col]
            for (j in 0 until 8) a[col][j] /= scale
            for (row in 0 until 4) {
                if (row == col) continue
                val factor = a[row][col]
                if (factor == 0.0) continue
                for (j in 0 until 8) a[row][j] -= factor * a[col][j]
            }
        }
        return FloatArray(16) { index -> a[index % 4][4 + index / 4].toFloat() }
    }

    private const val SINGULAR_EPSILON = 1e-12
}
