package app.velor.core.designsystem.component.installment

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class InstallmentCalendarMathTest {

    @Test
    fun `GIVEN two blanks WHEN building cells THEN three weeks start with two empty cells and day one`() {
        val cells = calendarCells(leadingBlanks = 2)
        assertEquals(21, cells.size)
        assertNull(cells[0])
        assertNull(cells[1])
        assertEquals(1, cells[2])
        assertEquals(19, cells.last())
    }

    @Test
    fun `GIVEN blanks out of range WHEN building cells THEN they are kept within a week`() {
        assertEquals(1, calendarCells(leadingBlanks = -3).first())
        assertEquals(1, calendarCells(leadingBlanks = 9)[6])
    }

    @Test
    fun `GIVEN a later first day WHEN building cells THEN they go from it to the end of the month`() {
        assertEquals((11..31).toList(), calendarCells(leadingBlanks = 0, firstDay = 11))
    }

    @Test
    fun `GIVEN a first day near the end WHEN building cells THEN nothing goes past day 31`() {
        val cells = calendarCells(leadingBlanks = 0, firstDay = 25)
        assertEquals((25..31).toList(), cells.filterNotNull())
        assertEquals(21, cells.size)
    }
}
