package io.github.arroziqi.mistar.core.measure.units

import org.junit.Assert.assertEquals
import org.junit.Test

class MeasureFormatterTest {

    @Test
    fun `metric lengths`() {
        assertEquals("1.25 m", MeasureFormatter(LengthUnit.METER).length(1.2499f))
        assertEquals("124.9 cm", MeasureFormatter(LengthUnit.CENTIMETER).length(1.2489f))
        assertEquals("1249 mm", MeasureFormatter(LengthUnit.MILLIMETER).length(1.2489f))
    }

    @Test
    fun `imperial lengths carry inches into feet`() {
        val f = MeasureFormatter(LengthUnit.FOOT_INCH)
        assertEquals("5′ 3.0″", f.length(1.6002f))
        // 11.98 in rounds to a whole foot, not 0′ 12.0″.
        assertEquals("1′ 0.0″", f.length(0.3043f))
        assertEquals("39.4 in", MeasureFormatter(LengthUnit.INCH).length(1f))
    }

    @Test
    fun `areas pick a readable unit`() {
        assertEquals("10.00 m²", MeasureFormatter(LengthUnit.METER).area(10f))
        assertEquals("50 cm²", MeasureFormatter(LengthUnit.CENTIMETER).area(0.005f))
        assertEquals("107.6 ft²", MeasureFormatter(LengthUnit.FOOT_INCH).area(10f))
    }
}
