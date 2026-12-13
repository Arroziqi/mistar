package io.github.arroziqi.mistar.core.measure.model

/** What the user is measuring. Each mode has its own pin rules; see [io.github.arroziqi.mistar.core.measure.draft.Draft]. */
enum class MeasureMode {
    /** A chain of straight runs: a single length, or a path made of several. */
    DISTANCE,

    /** A closed outline on a surface: area and perimeter. */
    AREA,

    /** A base pin on a surface and a top pin straight above it: vertical height. */
    HEIGHT,
}
