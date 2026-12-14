package io.github.arroziqi.mistar.core.measure.geometry

import io.github.arroziqi.mistar.core.measure.model.Vec3
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AimSolverTest {

    private val camera = Vec3(0f, 0.4f, 0f)

    /** Looking 45° down and forward from the camera. */
    private val ray = Ray(camera, Vec3(0f, -1f, -1f))

    private fun plane(y: Float, z: Float = -(0.4f - y)) = SurfaceHit(Vec3(0f, y, z), SurfaceHit.Kind.PLANE)
    private fun point(y: Float, z: Float = -(0.4f - y)) = SurfaceHit(Vec3(0f, y, z), SurfaceHit.Kind.FEATURE_POINT)

    @Test
    fun `nothing found means no aim`() {
        val solver = AimSolver()
        assertNull(solver.solve(ray, emptyList()))
        assertFalse(solver.hasSurface)
    }

    @Test
    fun `a plane under the lens wins over a feature point`() {
        val aim = AimSolver().solve(ray, listOf(point(0.05f), plane(0f)))!!
        assertEquals(Aim.Source.PLANE, aim.source)
        assertEquals(0f, aim.point.y, 0f)
    }

    @Test
    fun `a feature point is used when no plane is under the lens`() {
        val aim = AimSolver().solve(ray, listOf(point(0.02f)))!!
        assertEquals(Aim.Source.FEATURE_POINT, aim.source)
        assertEquals(0.02f, aim.point.y, 0f)
    }

    // A laptop (y = 0.02) on a desk (y = 0): each aim lands on what is under the lens, not on a
    // single height shared by the whole scene.
    @Test
    fun `each surface is aimed at its own height`() {
        val solver = AimSolver()
        assertEquals(0.02f, solver.solve(ray, listOf(plane(0.02f)))!!.point.y, 0f)
        assertEquals(0f, solver.solve(ray, listOf(plane(0f)))!!.point.y, 0f)
    }

    @Test
    fun `past the edge of a plane the aim stays on that plane`() {
        val solver = AimSolver()
        solver.solve(ray, listOf(plane(0f)))
        val aim = solver.solve(ray, emptyList())!!
        assertEquals(Aim.Source.EXTENDED_PLANE, aim.source)
        assertEquals(0f, aim.point.y, 1e-5f)
        assertEquals(-0.4f, aim.point.z, 1e-5f)
    }

    @Test
    fun `the plane aimed at last is the one extended`() {
        val solver = AimSolver()
        solver.solve(ray, listOf(plane(0f)))
        solver.solve(ray, listOf(plane(0.1f)))
        assertEquals(0.1f, solver.solve(ray, emptyList())!!.point.y, 1e-5f)
    }

    @Test
    fun `feature points do not move the extended plane`() {
        val solver = AimSolver()
        solver.solve(ray, listOf(plane(0f)))
        solver.solve(ray, listOf(point(0.2f)))
        assertEquals(0f, solver.solve(ray, emptyList())!!.point.y, 1e-5f)
    }

    @Test
    fun `hits right against the lens are ignored`() {
        val solver = AimSolver()
        val tooClose = SurfaceHit(Vec3(0f, 0.37f, -0.03f), SurfaceHit.Kind.PLANE)
        assertNull(solver.solve(ray, listOf(tooClose)))
        assertFalse(solver.hasSurface)
    }

    @Test
    fun `reset forgets the extended plane`() {
        val solver = AimSolver()
        solver.solve(ray, listOf(plane(0f)))
        assertTrue(solver.hasSurface)
        solver.reset()
        assertNull(solver.solve(ray, emptyList()))
    }
}
