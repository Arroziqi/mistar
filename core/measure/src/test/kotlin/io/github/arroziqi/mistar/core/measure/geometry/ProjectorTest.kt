package io.github.arroziqi.mistar.core.measure.geometry

import io.github.arroziqi.mistar.core.measure.model.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import kotlin.math.tan

class ProjectorTest {

    /** A GL-style perspective matrix looking down -Z from the origin. */
    private fun perspective(fovYDegrees: Float, aspect: Float, near: Float, far: Float): FloatArray {
        val f = 1f / tan(Math.toRadians(fovYDegrees / 2.0)).toFloat()
        return FloatArray(16).apply {
            this[0] = f / aspect
            this[5] = f
            this[10] = (far + near) / (near - far)
            this[11] = -1f
            this[14] = 2f * far * near / (near - far)
        }
    }

    private val projector = Projector(perspective(60f, 0.5f, 0.1f, 100f), 1000, 2000)

    @Test
    fun `a point straight ahead lands in the centre`() {
        val p = projector.project(Vec3(0f, 0f, -3f))!!
        assertEquals(500f, p.x, 0.01f)
        assertEquals(1000f, p.y, 0.01f)
    }

    @Test
    fun `points behind the camera are not projected`() {
        assertNull(projector.project(Vec3(0f, 0f, 3f)))
    }

    @Test
    fun `the centre ray points forward and round-trips through project`() {
        val ray = projector.centerRay()!!
        assertEquals(-1f, ray.direction.z, 1e-4f)
        val far = ray.pointAt(5f)
        val back = projector.project(far)!!
        assertEquals(500f, back.x, 0.05f)
        assertEquals(1000f, back.y, 0.05f)
    }

    @Test
    fun `invert of identity is identity`() {
        val id = Mat4.identity()
        val inv = Mat4.invert(id)!!
        for (i in 0 until 16) assertEquals(id[i], inv[i], 1e-6f)
    }
}
