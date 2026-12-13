package io.github.arroziqi.mistar.core.measure.model

/**
 * A point the user dropped.
 *
 * [id] stays stable for the pin's lifetime so the AR layer can keep an anchor for it and report the
 * anchor's refined [position] back every frame.
 */
data class Pin(val id: Long, val position: Vec3)
