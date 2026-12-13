package io.github.arroziqi.mistar.core.measure.geometry

import io.github.arroziqi.mistar.core.measure.model.Vec3

/** A position on the camera view in pixels, origin top-left, Y growing down. */
data class ScreenPoint(val x: Float, val y: Float)

/**
 * Converts between world space and the camera view for one frame.
 *
 * @param viewProjection `projection * view`, column-major.
 */
class Projector(
    private val viewProjection: FloatArray,
    val viewportWidth: Int,
    val viewportHeight: Int,
) {
    private val inverse: FloatArray? by lazy { Mat4.invert(viewProjection) }

    /** Where [world] appears on screen, or null when it is behind the camera. */
    fun project(world: Vec3): ScreenPoint? {
        val clip = Mat4.transform(viewProjection, world.x, world.y, world.z)
        val w = clip[3]
        if (w <= MIN_W) return null
        val ndcX = clip[0] / w
        val ndcY = clip[1] / w
        return ScreenPoint(
            x = (ndcX + 1f) / 2f * viewportWidth,
            y = (1f - ndcY) / 2f * viewportHeight,
        )
    }

    /** The ray from the camera through pixel ([x], [y]), or null for a degenerate matrix. */
    fun rayThrough(x: Float, y: Float): Ray? {
        val inv = inverse ?: return null
        val ndcX = 2f * x / viewportWidth - 1f
        val ndcY = 1f - 2f * y / viewportHeight
        val near = unproject(inv, ndcX, ndcY, -1f) ?: return null
        val far = unproject(inv, ndcX, ndcY, 1f) ?: return null
        return Ray(near, far - near)
    }

    fun centerRay(): Ray? = rayThrough(viewportWidth / 2f, viewportHeight / 2f)

    private fun unproject(inv: FloatArray, ndcX: Float, ndcY: Float, ndcZ: Float): Vec3? {
        val p = Mat4.transform(inv, ndcX, ndcY, ndcZ)
        if (p[3] == 0f) return null
        return Vec3(p[0] / p[3], p[1] / p[3], p[2] / p[3])
    }

    private companion object {
        const val MIN_W = 1e-5f
    }
}
