package app.velor.core.designsystem.component.pace

import app.velor.core.designsystem.component.pace.enums.Pace
import kotlin.test.Test
import kotlin.test.assertEquals

class PaceTest {

    @Test
    fun `GIVEN free per day at or above the average WHEN rating THEN it is calm`() {
        assertEquals(Pace.Calm, Pace.of(freePerDay = 10_000, averagePerDay = 10_000))
        assertEquals(Pace.Calm, Pace.of(freePerDay = 25_000, averagePerDay = 10_000))
    }

    @Test
    fun `GIVEN free per day from half of the average WHEN rating THEN it needs attention`() {
        assertEquals(Pace.Attention, Pace.of(freePerDay = 5_000, averagePerDay = 10_000))
        assertEquals(Pace.Attention, Pace.of(freePerDay = 9_999, averagePerDay = 10_000))
    }

    @Test
    fun `GIVEN free per day below half of the average WHEN rating THEN it is tight`() {
        assertEquals(Pace.Tight, Pace.of(freePerDay = 4_999, averagePerDay = 10_000))
        assertEquals(Pace.Tight, Pace.of(freePerDay = -100, averagePerDay = 10_000))
    }

    @Test
    fun `GIVEN no spending yet WHEN rating THEN it is calm`() {
        assertEquals(Pace.Calm, Pace.of(freePerDay = 0, averagePerDay = 0))
    }
}
