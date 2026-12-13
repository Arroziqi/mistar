package io.github.arroziqi.mistar.core.measure.units

import java.util.Locale
import kotlin.math.roundToInt

/**
 * Turns metres into the text shown on screen, in the user's [unit].
 *
 * Precision is chosen per unit so every reading carries about the same real-world resolution
 * (around a millimetre to a centimetre), which is what phone AR can honestly deliver.
 */
class MeasureFormatter(val unit: LengthUnit, private val locale: Locale = Locale.US) {

    fun length(meters: Float): String = when (unit) {
        LengthUnit.METER -> "${decimal(meters, 2)} m"
        LengthUnit.CENTIMETER -> "${decimal(meters * CM_PER_M, 1)} cm"
        LengthUnit.MILLIMETER -> "${(meters * MM_PER_M).roundToInt()} mm"
        LengthUnit.INCH -> "${decimal(meters * IN_PER_M, 1)} in"
        LengthUnit.FOOT_INCH -> feetAndInches(meters)
    }

    /** Areas use m² (or cm² for tiny shapes) in metric and ft² (or in²) in imperial. */
    fun area(squareMeters: Float): String = when (unit.system) {
        UnitSystem.METRIC ->
            if (squareMeters < SMALL_AREA_SQM) "${decimal(squareMeters * CM_PER_M * CM_PER_M, 0)} cm²"
            else "${decimal(squareMeters, 2)} m²"

        UnitSystem.IMPERIAL -> {
            val squareFeet = squareMeters * FT_PER_M * FT_PER_M
            if (squareFeet < 1f) "${decimal(squareMeters * IN_PER_M * IN_PER_M, 0)} in²"
            else "${decimal(squareFeet, 1)} ft²"
        }
    }

    private fun feetAndInches(meters: Float): String {
        // Round once, on the smallest shown step, so 11.96 in becomes 1′ 0.0″ and never 0′ 12.0″.
        val tenthsOfInch = (meters * IN_PER_M * 10f).roundToInt()
        val feet = tenthsOfInch / TENTHS_PER_FOOT
        val inches = (tenthsOfInch % TENTHS_PER_FOOT) / 10f
        return "$feet′ ${decimal(inches, 1)}″"
    }

    private fun decimal(value: Float, places: Int): String = String.format(locale, "%.${places}f", value)

    companion object {
        const val CM_PER_M = 100f
        const val MM_PER_M = 1000f
        const val IN_PER_M = 39.370079f
        const val FT_PER_M = 3.2808399f
        private const val TENTHS_PER_FOOT = 120
        private const val SMALL_AREA_SQM = 0.01f
    }
}
