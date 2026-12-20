package app.velor.core.designsystem.component.hero

import kotlin.test.Test
import kotlin.test.assertEquals

class FreePerDayBreakdownTest {

    @Test
    fun `GIVEN nothing pending WHEN computing the leftover THEN it is income minus expenses`() {
        assertEquals(499_749L, projectedLeftoverCents(500_000L, 0L, 251L, 0L))
    }

    @Test
    fun `GIVEN pending entries WHEN computing the leftover THEN they count on their side`() {
        assertEquals(2_242_533L, projectedLeftoverCents(3_321_032L, 160_800L, 1_033_082L, 206_217L))
    }

    @Test
    fun `GIVEN expenses above the income WHEN computing the leftover THEN it is negative`() {
        assertEquals(-5_000L, projectedLeftoverCents(10_000L, 0L, 12_000L, 3_000L))
    }
}
