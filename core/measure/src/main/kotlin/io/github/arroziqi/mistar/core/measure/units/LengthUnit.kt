package io.github.arroziqi.mistar.core.measure.units

enum class UnitSystem { METRIC, IMPERIAL }

/** The unit lengths are shown in. Areas follow the same system (see [MeasureFormatter.area]). */
enum class LengthUnit(val label: String, val system: UnitSystem) {
    METER("Meters (m)", UnitSystem.METRIC),
    CENTIMETER("Centimeters (cm)", UnitSystem.METRIC),
    MILLIMETER("Millimeters (mm)", UnitSystem.METRIC),
    FOOT_INCH("Feet & inches (ft in)", UnitSystem.IMPERIAL),
    INCH("Inches (in)", UnitSystem.IMPERIAL),
}
