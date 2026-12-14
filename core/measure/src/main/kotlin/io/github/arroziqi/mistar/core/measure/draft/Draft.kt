package io.github.arroziqi.mistar.core.measure.draft

import io.github.arroziqi.mistar.core.measure.model.MeasureMode
import io.github.arroziqi.mistar.core.measure.model.Pin
import io.github.arroziqi.mistar.core.measure.model.Vec3

/**
 * A measurement being built, pin by pin.
 *
 * Immutable: every operation returns a new draft, which keeps the ViewModel a simple reducer and
 * makes every rule below a one-line unit test.
 */
data class Draft(
    val mode: MeasureMode,
    val pins: List<Pin> = emptyList(),
    val closed: Boolean = false,
) {

    val lastPin: Pin? get() = pins.lastOrNull()

    val isEmpty: Boolean get() = pins.isEmpty()

    /** True once the draft has a result worth showing and saving. */
    val isComplete: Boolean
        get() = when (mode) {
            MeasureMode.DISTANCE -> pins.size >= 2
            MeasureMode.AREA -> closed
            MeasureMode.HEIGHT -> pins.size == HEIGHT_PINS
        }

    /** Whether another pin may be placed at all. */
    val acceptsPins: Boolean
        get() = when (mode) {
            MeasureMode.DISTANCE -> true
            MeasureMode.AREA -> !closed
            MeasureMode.HEIGHT -> pins.size < HEIGHT_PINS
        }

    val canClose: Boolean get() = mode == MeasureMode.AREA && !closed && pins.size >= MIN_AREA_PINS

    val canUndo: Boolean get() = pins.isNotEmpty()

    /** True when a pin at [candidate] would close the outline instead of adding a corner. */
    fun wouldClose(candidate: Vec3, rules: DraftRules = DraftRules()): Boolean {
        if (!canClose) return false
        return candidate.distanceTo(pins.first().position) < closeRadius(rules)
    }

    fun place(candidate: Vec3, id: Long, rules: DraftRules = DraftRules()): Placement {
        if (!acceptsPins) return Placement.Rejected(RejectReason.FULL)
        if (wouldClose(candidate, rules)) return Placement.Closed(copy(closed = true))
        val previous = lastPin
        if (previous != null && previous.position.distanceTo(candidate) < rules.minPinSpacingMeters) {
            return Placement.Rejected(RejectReason.TOO_CLOSE)
        }
        val pin = Pin(id, candidate)
        return Placement.Added(copy(pins = pins + pin), pin)
    }

    /** Re-opens a closed outline first; otherwise removes the newest pin. */
    fun undo(): Draft = when {
        closed -> copy(closed = false)
        pins.isEmpty() -> this
        else -> copy(pins = pins.dropLast(1))
    }

    fun close(): Draft = if (canClose) copy(closed = true) else this

    fun cleared(): Draft = Draft(mode)

    /** The same draft in another mode, starting empty: pins of one mode mean nothing in another. */
    fun switchedTo(newMode: MeasureMode): Draft = if (newMode == mode) this else Draft(newMode)

    /**
     * The same draft with pins moved to [positions] (by pin id), as ARCore refines the anchors
     * behind them. Pins without an entry, or that moved less than [epsilonMeters], stay put; when
     * nothing moved the very same draft is returned, so callers can skip work.
     */
    fun withPinPositions(positions: Map<Long, Vec3>, epsilonMeters: Float = 0.001f): Draft {
        if (positions.isEmpty()) return this
        var moved = false
        val next = pins.map { pin ->
            val refined = positions[pin.id]
            if (refined == null || refined.distanceTo(pin.position) < epsilonMeters) {
                pin
            } else {
                moved = true
                pin.copy(position = refined)
            }
        }
        return if (moved) copy(pins = next) else this
    }

    /** The draft as it would be with a pin at [candidate]: drives the live readout while aiming. */
    fun preview(candidate: Vec3): Draft =
        if (!acceptsPins || isEmpty) this else copy(pins = pins + Pin(PREVIEW_PIN_ID, candidate))

    private fun closeRadius(rules: DraftRules): Float {
        val shortestEdge = pins.zipWithNext { a, b -> a.position.distanceTo(b.position) }.minOrNull()
            ?: return rules.closeSnapMeters
        return minOf(rules.closeSnapMeters, shortestEdge * rules.closeSnapEdgeFraction)
    }

    companion object {
        const val HEIGHT_PINS = 2
        const val MIN_AREA_PINS = 3

        /** Id of the temporary pin used by [preview]. Real pin ids are non-negative. */
        const val PREVIEW_PIN_ID = -1L
    }
}

sealed interface Placement {
    data class Added(val draft: Draft, val pin: Pin) : Placement
    data class Closed(val draft: Draft) : Placement
    data class Rejected(val reason: RejectReason) : Placement
}

enum class RejectReason {
    /** The pin landed on top of the previous one. */
    TOO_CLOSE,

    /** The mode takes no more pins (a closed area, a finished height). */
    FULL,
}
