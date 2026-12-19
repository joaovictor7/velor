package app.velor.feature.transactions.domain.quickentry

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.yearMonth

private const val DAYS_IN_WEEK = 7
private const val YEAR_DIGITS = 4
private const val MAX_PART_DIGITS = 2
private const val MONTHS_IN_YEAR = 12
private const val YEAR_WINDOW = 50

private class DateAttempt(val first: Int, val last: Int, val date: LocalDate?)

internal fun QuickEntryScan.recognizeDate() {
    val today = context.today
    val attempts = ArrayList<DateAttempt>()
    var index = 0
    while (index < tokens.size) {
        val attempt = if (consumed[index]) null else dateAttemptAt(index, today)
        if (attempt == null) {
            index++
        } else {
            attempts += attempt
            index = attempt.last + 1
        }
    }
    val valid = attempts.filter { it.date != null }
    if (attempts.size > valid.size) warnings += QuickEntryWarning.InvalidDate
    val distinct = valid.mapNotNull { it.date }.distinct()
    val date = distinct.singleOrNull()
    if (distinct.size > 1) warnings += QuickEntryWarning.AmbiguousDate
    if (date != null) {
        val ranges = valid.map { consume(it.first, it.last) }
        this.date = QuickEntryField(date, QuickEntryOrigin.WRITTEN, ranges)
    }
}

private fun QuickEntryScan.dateAttemptAt(index: Int, today: LocalDate): DateAttempt? {
    val token = tokens[index]
    return when {
        token.kind == TokenKind.NUMBER -> slashDate(index, today)
        token.kind != TokenKind.WORD -> null
        token.norm in words.today -> DateAttempt(index, index, today)
        token.norm in words.yesterday -> DateAttempt(index, index, today.minus(1, DateTimeUnit.DAY))
        token.norm in words.dayBeforeYesterday -> DateAttempt(index, index, today.minus(2, DateTimeUnit.DAY))
        else -> weekdayDate(index, today) ?: dayOfMonthDate(index, today)
    }
}

private fun QuickEntryScan.weekdayDate(index: Int, today: LocalDate): DateAttempt? {
    val match = words.weekdays.matchesAt(tokens, consumed, index).maxByOrNull { it.wordCount } ?: return null
    return DateAttempt(match.first, match.last, mostRecent(match.value, today))
}

private fun mostRecent(day: DayOfWeek, today: LocalDate): LocalDate {
    val back = (today.dayOfWeek.ordinal - day.ordinal + DAYS_IN_WEEK) % DAYS_IN_WEEK
    return today.minus(back, DateTimeUnit.DAY)
}

private fun QuickEntryScan.dayOfMonthDate(index: Int, today: LocalDate): DateAttempt? {
    if (tokens[index].norm !in words.dayMarkers) return null
    val numberIndex = index + 1
    val number = tokens.getOrNull(numberIndex) ?: return null
    if (number.kind != TokenKind.NUMBER || consumed[numberIndex] || !number.norm.all(Char::isAsciiDigit)) return null
    excluded[numberIndex] = true
    val day = number.norm.toIntOrNull()
    val month = today.yearMonth
    val date = if (day != null && day in 1..month.numberOfDays) LocalDate(today.year, month.month, day) else null
    return DateAttempt(index, numberIndex, date)
}

private fun QuickEntryScan.slashDate(index: Int, today: LocalDate): DateAttempt? {
    val norm = tokens[index].norm
    if ('/' !in norm) return null
    excluded[index] = true
    return DateAttempt(index, index, parseSlashDate(norm, today))
}

private fun parseSlashDate(norm: String, today: LocalDate): LocalDate? {
    val parts = norm.split('/')
    if (parts.size !in 2..3 || parts.any { it.isEmpty() || !it.all(Char::isAsciiDigit) }) return null
    if (parts[0].length > MAX_PART_DIGITS || parts[1].length > MAX_PART_DIGITS) return null
    val day = parts[0].toInt()
    val monthNumber = parts[1].toInt()
    val year = if (parts.size == 3) {
        parts[2].takeIf { it.length == YEAR_DIGITS }?.toInt() ?: return null
    } else {
        today.year
    }
    if (monthNumber !in 1..MONTHS_IN_YEAR || year !in today.year - YEAR_WINDOW..today.year + YEAR_WINDOW) return null
    val month = YearMonth(year, monthNumber)
    return if (day in 1..month.numberOfDays) LocalDate(year, month.month, day) else null
}
