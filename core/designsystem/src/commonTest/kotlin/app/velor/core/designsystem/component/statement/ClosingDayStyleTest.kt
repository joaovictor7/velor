package app.velor.core.designsystem.component.statement

import app.velor.core.designsystem.component.statement.enums.ClosingDayState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ClosingDayStyleTest {

    @Test
    fun `GIVEN no day WHEN styling THEN every day is plain`() {
        assertTrue((1..CLOSING_DAYS).all { closingDayStyle(it, null).state == ClosingDayState.Other })
    }

    @Test
    fun `GIVEN a closing day WHEN styling THEN only the days before it are in the statement`() {
        listOf(1, 8, 25, 31).forEach { closing ->
            val days = (1..CLOSING_DAYS).groupBy { closingDayStyle(it, closing).state }
            assertEquals((1 until closing).toList(), days[ClosingDayState.InStatement].orEmpty())
            assertEquals(listOf(closing), days[ClosingDayState.Selected])
        }
    }

    @Test
    fun `GIVEN day 25 WHEN styling THEN the band is rounded at the row ends and on the day before`() {
        val styles = (1 until 25).associateWith { closingDayStyle(it, 25) }
        assertEquals(setOf(1, 8, 15, 22), styles.filterValues { it.roundStart }.keys)
        assertEquals(setOf(7, 14, 21, 24), styles.filterValues { it.roundEnd }.keys)
    }

    @Test
    fun `GIVEN day 8 WHEN styling THEN the band ends with the first row`() {
        assertTrue(closingDayStyle(7, 8).roundEnd)
        assertFalse(closingDayStyle(6, 8).roundEnd)
    }
}
