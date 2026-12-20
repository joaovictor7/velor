package app.velor.core.designsystem.component.installment

internal const val CALENDAR_WEEKS = 3
internal const val CALENDAR_COLUMNS = 7
private const val LAST_MONTH_DAY = 31

internal fun calendarCells(leadingBlanks: Int, firstDay: Int = 1): List<Int?> {
    val blanks = leadingBlanks.coerceIn(0, CALENDAR_COLUMNS - 1)
    return List(CALENDAR_WEEKS * CALENDAR_COLUMNS) { index ->
        (index - blanks + firstDay).takeIf { it in firstDay..LAST_MONTH_DAY }
    }
}
