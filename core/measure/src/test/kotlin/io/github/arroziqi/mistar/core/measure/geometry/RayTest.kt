package io.github.arroziqi.mistar.core.measure.geometry

import io.github.arroziqi.mistar.core.measure.model.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RayTest {

    @Test
    fun `downward ray hits the floor below`() {
        val ray = Ray(Vec3(0f, 1.5f, 0f), Vec3(0f, -1f, -1f))
        val hit = ray.intersectHorizontalPlane(0f)!!
        assertEquals(0f, hit.y, 1e-5f)
        assertEquals(-1.5f, hit.z, 1e-5f)
    }

    @Test
    fun `rays that point up or graze the plane never hit`() {
        assertNull(Ray(Vec3(0f, 1.5f, 0f), Vec3(0f, 1f, -1f)).intersectHorizontalPlane(0f))
        assertNull(Ray(Vec3(0f, 1.5f, 0f), Vec3(0f, -0.001f, -1f)).intersectHorizontalPlane(0f))
    }

    @Test
    fun `aiming above a base pin slides the target up the pole`() {
        // Camera 2 m in front of the base, eye level 1.5 m, looking horizontally at it.
        val ray = Ray(Vec3(0f, 1.5f, 2f), Vec3(0f, 0f, -1f))
        val top = ray.closestPointOnVerticalLine(Vec3(0f, 0f, 0f))!!
        assertEquals(1.5f, top.y, 1e-4f)
        assertEquals(0f, top.x, 0f)
    }

    @Test
    fun `looking along the pole has no answer`() {
        assertNull(Ray(Vec3(0f, 2f, 0f), Vec3(0f, -1f, 0f)).closestPointOnVerticalLine(Vec3.Zero))
    }
}
