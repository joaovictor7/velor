package app.velor.core.designsystem.component.installment

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InstallmentRangeMathTest {

    @Test
    fun `GIVEN numbers beyond the total WHEN validating THEN only the existing ones stay in order`() {
        assertEquals(listOf(1, 11, 12), validHighlights(setOf(12, 13, 0, 11, -3, 1), total = 12))
    }

    @Test
    fun `GIVEN one installment or neighbours WHEN checking THEN they are continuous`() {
        assertTrue(listOf(7).isContinuous())
        assertTrue((7..12).toList().isContinuous())
    }

    @Test
    fun `GIVEN a paid installment in the middle WHEN checking THEN the list is not continuous`() {
        assertFalse(listOf(7, 8, 10, 11, 12).isContinuous())
    }

    @Test
    fun `GIVEN nothing highlighted WHEN checking THEN the list is empty and not continuous`() {
        assertEquals(emptyList(), validHighlights(emptySet(), total = 12))
        assertFalse(emptyList<Int>().isContinuous())
    }
}
