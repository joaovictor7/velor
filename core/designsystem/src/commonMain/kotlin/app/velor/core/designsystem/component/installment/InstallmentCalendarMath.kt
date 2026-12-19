package app.velor.core.designsystem.component.installment

internal const val CALENDAR_WEEKS = 3
internal const val CALENDAR_COLUMNS = 7

internal fun calendarCells(leadingBlanks: Int): List<Int?> {
    val blanks = leadingBlanks.coerceIn(0, CALENDAR_COLUMNS - 1)
    return List(CALENDAR_WEEKS * CALENDAR_COLUMNS) { index -> (index - blanks + 1).takeIf { it >= 1 } }
}
