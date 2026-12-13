package io.github.arroziqi.mistar.core.measure.model

import kotlin.math.hypot
import kotlin.math.sqrt

/**
 * A point or direction in ARCore world space, in metres.
 *
 * ARCore's world is right-handed with +Y pointing up (against gravity), which is the only axis
 * convention the rest of the measuring code relies on.
 */
data class Vec3(val x: Float, val y: Float, val z: Float) {

    operator fun plus(other: Vec3): Vec3 = Vec3(x + other.x, y + other.y, z + other.z)

    operator fun minus(other: Vec3): Vec3 = Vec3(x - other.x, y - other.y, z - other.z)

    operator fun times(scale: Float): Vec3 = Vec3(x * scale, y * scale, z * scale)

    infix fun dot(other: Vec3): Float = x * other.x + y * other.y + z * other.z

    infix fun cross(other: Vec3): Vec3 = Vec3(
        y * other.z - z * other.y,
        z * other.x - x * other.z,
        x * other.y - y * other.x,
    )

    val length: Float get() = sqrt(this dot this)

    fun distanceTo(other: Vec3): Float = (this - other).length

    /** Distance seen from above, ignoring height. */
    fun horizontalDistanceTo(other: Vec3): Float = hypot(x - other.x, z - other.z)

    fun normalized(): Vec3 {
        val len = length
        return if (len == 0f) this else this * (1f / len)
    }

    companion object {
        val Zero = Vec3(0f, 0f, 0f)
        val Up = Vec3(0f, 1f, 0f)
    }
}
