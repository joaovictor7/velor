package app.velor.core.designsystem.component.progress

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ProgressMathTest {

    @Test
    fun `GIVEN fractions out of range WHEN clamping THEN they stay between zero and one`() {
        assertEquals(0f, clampFraction(-0.3f))
        assertEquals(1f, clampFraction(1.7f))
        assertEquals(0.4f, clampFraction(0.4f))
    }

    @Test
    fun `GIVEN not a number WHEN clamping THEN it is empty`() {
        assertEquals(0f, clampFraction(Float.NaN))
    }

    @Test
    fun `GIVEN a current beyond the total WHEN counting marks THEN it stops at the total`() {
        assertEquals(10, filledMarks(current = 12, total = 10))
        assertEquals(0, filledMarks(current = -1, total = 10))
        assertEquals(0, filledMarks(current = 3, total = 0))
    }

    @Test
    fun `GIVEN installments WHEN computing the fraction THEN it is the share paid`() {
        assertEquals(0.4f, installmentFraction(current = 4, total = 10))
        assertEquals(0f, installmentFraction(current = 4, total = 0))
    }

    @Test
    fun `GIVEN more than 24 installments WHEN spacing THEN the marks are dense`() {
        assertFalse(isDense(24))
        assertTrue(isDense(25))
    }
}
