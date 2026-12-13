package io.github.arroziqi.mistar.core.measure.geometry

import io.github.arroziqi.mistar.core.measure.model.Vec3
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackingGuardTest {

    @Test
    fun `hand movement is not a jump`() {
        val guard = TrackingGuard()
        assertFalse(guard.onFrame(true, Vec3(0f, 1.4f, 0f)))
        assertFalse(guard.onFrame(true, Vec3(0.03f, 1.41f, 0f)))
    }

    @Test
    fun `a metre in one frame is a tracker reset`() {
        val guard = TrackingGuard()
        guard.onFrame(true, Vec3(0f, 1.4f, 0f))
        assertTrue(guard.onFrame(true, Vec3(1.2f, 1.4f, 0f)))
    }

    @Test
    fun `frames without tracking widen the allowance`() {
        val guard = TrackingGuard(maxStepMeters = 0.3f, lostFrameAllowanceMeters = 0.06f)
        guard.onFrame(true, Vec3.Zero)
        repeat(20) { guard.onFrame(false, Vec3.Zero) }
        // 1 m after 20 lost frames is within 0.3 + 20 * 0.06 = 1.5 m: the user walked.
        assertFalse(guard.onFrame(true, Vec3(1f, 0f, 0f)))
    }
}
