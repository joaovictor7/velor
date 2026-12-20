package app.velor.core.designsystem.component.statement

import app.velor.core.designsystem.component.installment.CALENDAR_COLUMNS
import app.velor.core.designsystem.component.statement.enums.ClosingDayState

internal const val CLOSING_DAYS = 31

internal class ClosingDayStyle(val state: ClosingDayState, val roundStart: Boolean, val roundEnd: Boolean)

/**
 * How [day] is drawn when [selectedDay] closes the statement: the days before it form a band that is continuous in
 * each row and rounded only at the ends of the band (row start and the day before the chosen one); the chosen day
 * and the others are rounded on every side. With no day or day 1 there is no band.
 */
internal fun closingDayStyle(day: Int, selectedDay: Int?): ClosingDayStyle = when {
    selectedDay == null -> ClosingDayStyle(ClosingDayState.Other, roundStart = true, roundEnd = true)
    day == selectedDay -> ClosingDayStyle(ClosingDayState.Selected, roundStart = true, roundEnd = true)
    day < selectedDay -> ClosingDayStyle(
        state = ClosingDayState.InStatement,
        roundStart = day % CALENDAR_COLUMNS == 1,
        roundEnd = day % CALENDAR_COLUMNS == 0 || day == selectedDay - 1,
    )
    else -> ClosingDayStyle(ClosingDayState.Other, roundStart = true, roundEnd = true)
}
