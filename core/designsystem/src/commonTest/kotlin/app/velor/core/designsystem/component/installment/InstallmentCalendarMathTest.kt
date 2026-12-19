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
}
