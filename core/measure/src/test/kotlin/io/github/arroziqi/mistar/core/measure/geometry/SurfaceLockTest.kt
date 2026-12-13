package io.github.arroziqi.mistar.core.measure.geometry

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SurfaceLockTest {

    @Test
    fun `a detected plane locks immediately`() {
        val lock = SurfaceLock()
        assertTrue(lock.offerPlane(planeY = 0f, cameraY = 1.4f, areaSqm = 0.5f))
        assertEquals(SurfaceLevel(0f, SurfaceSource.DETECTED_PLANE), lock.level)
    }

    @Test
    fun `the surface follows the plane being aimed at`() {
        val lock = SurfaceLock()
        lock.offerPlane(planeY = 0f, cameraY = 1.4f, areaSqm = 2f)
        assertTrue(lock.offerPlane(planeY = 0.75f, cameraY = 1.4f, areaSqm = 0.3f))
        assertEquals(0.75f, lock.level!!.y, 0f)
    }

    @Test
    fun `planes above the camera are ignored`() {
        val lock = SurfaceLock()
        assertFalse(lock.offerPlane(planeY = 2f, cameraY = 1.4f, areaSqm = 1f))
        assertNull(lock.level)
    }

    @Test
    fun `feature points lock on their median once enough agree`() {
        val lock = SurfaceLock(SurfaceLock.Config(requiredPoints = 4, pointWindow = 6))
        listOf(0.01f, -0.01f, 0.0f).forEach { assertFalse(lock.offerPoint(it, cameraY = 1.3f)) }
        assertTrue(lock.offerPoint(0.005f, cameraY = 1.3f))
        assertEquals(SurfaceSource.FEATURE_POINTS, lock.level!!.source)
        assertEquals(0.005f, lock.level!!.y, 0.011f)
    }

    @Test
    fun `falls back to an estimate after the search times out`() {
        val lock = SurfaceLock(SurfaceLock.Config(estimateAfterFrames = 3, assumedCameraHeightMeters = 1.2f))
        assertFalse(lock.onTrackedFrame(1.5f))
        assertFalse(lock.onTrackedFrame(1.5f))
        assertTrue(lock.onTrackedFrame(1.5f))
        assertEquals(SurfaceSource.ESTIMATED, lock.level!!.source)
        assertEquals(0.3f, lock.level!!.y, 1e-5f)
    }

    @Test
    fun `a real plane replaces an estimate`() {
        val lock = SurfaceLock(SurfaceLock.Config(estimateAfterFrames = 1))
        lock.onTrackedFrame(1.5f)
        assertTrue(lock.offerPlane(planeY = 0f, cameraY = 1.5f, areaSqm = 0.4f))
        assertEquals(SurfaceSource.DETECTED_PLANE, lock.level!!.source)
    }
}
