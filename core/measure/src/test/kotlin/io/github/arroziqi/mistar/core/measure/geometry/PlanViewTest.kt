package io.github.arroziqi.mistar.core.measure.geometry

import io.github.arroziqi.mistar.core.measure.model.MeasureMode
import io.github.arroziqi.mistar.core.measure.model.Vec3
import org.junit.Assert.assertEquals
import org.junit.Test

class PlanViewTest {

    @Test
    fun `a wide rectangle keeps its proportions and is centred`() {
        val plan = PlanView.of(
            MeasureMode.AREA,
            listOf(Vec3(0f, 0f, 0f), Vec3(4f, 0f, 0f), Vec3(4f, 0f, 2f), Vec3(0f, 0f, 2f)),
        )
        assertEquals(PlanPoint(0f, 0.25f), plan[0])
        assertEquals(PlanPoint(1f, 0.75f), plan[2])
    }
}
