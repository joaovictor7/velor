package app.velor.feature.transactions.domain.quickentry

import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth
import kotlin.math.abs

private const val DAYS_IN_WEEK = 7
private const val YEAR_DIGITS = 4
private const val SHORT_YEAR_DIGITS = 2
private const val SHORT_YEAR_BASE = 2000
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
    if (hasUnreadRelativeMarker(attempts)) {
        warnings += QuickEntryWarning.UnrecognizedDate
        return
    }
    val distinct = valid.mapNotNull { it.date }.distinct()
    val date = distinct.singleOrNull()
    if (distinct.size > 1) warnings += QuickEntryWarning.AmbiguousDate
    if (date != null) {
        val ranges = valid.map { consume(it.first, it.last) }
        this.date = QuickEntryField(date, QuickEntryOrigin.WRITTEN, ranges)
    }
}

private fun QuickEntryScan.hasUnreadRelativeMarker(attempts: List<DateAttempt>) = tokens.indices.any { position ->
    !consumed[position] && attempts.none { position in it.first..it.last } &&
        (words.nextMarkers.matchesAt(tokens, consumed, position).isNotEmpty() ||
            words.previousMarkers.matchesAt(tokens, consumed, position).isNotEmpty())
}

private fun QuickEntryScan.dateAttemptAt(index: Int, today: LocalDate): DateAttempt? {
    val token = tokens[index]
    return when {
        token.kind == TokenKind.NUMBER -> slashDate(index, today) ?: monthNameDate(index, index, today)
        token.kind != TokenKind.WORD -> null
        token.norm in words.today -> DateAttempt(index, index, today)
        token.norm in words.yesterday -> DateAttempt(index, index, today.minus(1, DateTimeUnit.DAY))
        token.norm in words.dayBeforeYesterday -> DateAttempt(index, index, today.minus(2, DateTimeUnit.DAY))
        else -> dayAfterTomorrowDate(index, today) ?: tomorrowDate(index, today) ?: weekdayDate(index, today)
            ?: dayOfMonthDate(index, today)
    }
}

private fun QuickEntryScan.dayAfterTomorrowDate(index: Int, today: LocalDate): DateAttempt? {
    val match = words.dayAfterTomorrow.matchesAt(tokens, consumed, index).firstOrNull() ?: return null
    return DateAttempt(match.first, match.last, today.plus(2, DateTimeUnit.DAY))
}

private fun QuickEntryScan.tomorrowDate(index: Int, today: LocalDate): DateAttempt? =
    if (tokens[index].norm in words.tomorrow) DateAttempt(index, index, today.plus(1, DateTimeUnit.DAY)) else null

private fun QuickEntryScan.markerAt(position: Int, index: PhraseIndex<Unit>): PhraseMatch<Unit>? =
    if (position in tokens.indices) index.matchesAt(tokens, consumed, position).firstOrNull() else null

private fun QuickEntryScan.weekdayDate(index: Int, today: LocalDate): DateAttempt? {
    val match = words.weekdays.matchesAt(tokens, consumed, index).maxByOrNull { it.wordCount } ?: return null
    val following = tokens.getOrNull(match.last + 1)
    val notADay = following != null && following.kind == TokenKind.WORD &&
        (following.norm in words.nonDateFollowers || following.norm in words.installmentNouns)
    if (notADay) return null
    val nextAfter = markerAt(match.last + 1, words.nextMarkers)
    val previousAfter = markerAt(match.last + 1, words.previousMarkers)
    val nextBefore = markerAt(match.first - 1, words.nextMarkers)?.takeIf { it.last == match.first - 1 }
    val previousBefore = markerAt(match.first - 1, words.previousMarkers)?.takeIf { it.last == match.first - 1 }
    val next = nextAfter ?: nextBefore
    val previous = previousAfter ?: previousBefore
    val modifier = next ?: previous
    val date = when {
        next != null -> upcoming(match.value, today)
        previous != null -> earlier(match.value, today)
        else -> mostRecent(match.value, today)
    }
    return DateAttempt(
        first = minOf(match.first, modifier?.first ?: match.first),
        last = maxOf(match.last, modifier?.last ?: match.last),
        date = date,
    )
}

private fun mostRecent(day: DayOfWeek, today: LocalDate): LocalDate {
    val back = (today.dayOfWeek.ordinal - day.ordinal + DAYS_IN_WEEK) % DAYS_IN_WEEK
    return today.minus(back, DateTimeUnit.DAY)
}

private fun earlier(day: DayOfWeek, today: LocalDate): LocalDate {
    val back = (today.dayOfWeek.ordinal - day.ordinal + DAYS_IN_WEEK) % DAYS_IN_WEEK
    return today.minus(if (back == 0) DAYS_IN_WEEK else back, DateTimeUnit.DAY)
}

private fun upcoming(day: DayOfWeek, today: LocalDate): LocalDate {
    val ahead = (day.ordinal - today.dayOfWeek.ordinal + DAYS_IN_WEEK) % DAYS_IN_WEEK
    return today.plus(if (ahead == 0) DAYS_IN_WEEK else ahead, DateTimeUnit.DAY)
}

private fun QuickEntryScan.dayOfMonthDate(index: Int, today: LocalDate): DateAttempt? {
    if (tokens[index].norm !in words.dayMarkers) return null
    val numberIndex = index + 1
    val number = tokens.getOrNull(numberIndex) ?: return null
    if (number.kind != TokenKind.NUMBER || consumed[numberIndex] || !number.norm.all(Char::isAsciiDigit)) return null
    monthNameDate(index, numberIndex, today)?.let { return it }
    excluded[numberIndex] = true
    val day = number.norm.toIntOrNull()
    val month = today.yearMonth
    val date = if (day != null && day in 1..month.numberOfDays) LocalDate(today.year, month.month, day) else null
    return DateAttempt(index, numberIndex, date)
}

private fun QuickEntryScan.monthNameDate(first: Int, numberIndex: Int, today: LocalDate): DateAttempt? {
    val number = tokens.getOrNull(numberIndex) ?: return null
    if (number.kind != TokenKind.NUMBER || consumed[numberIndex] || !number.norm.all(Char::isAsciiDigit)) return null
    if (!isWordAt(numberIndex + 1, words.origin) || numberIndex + 2 !in tokens.indices) return null
    val month = words.months.matchesAt(tokens, consumed, numberIndex + 2).maxByOrNull { it.wordCount } ?: return null
    var last = month.last
    var year: Int? = null
    val yearToken = tokens.getOrNull(last + 2)
    if (isWordAt(last + 1, words.origin) && yearToken != null && yearToken.kind == TokenKind.NUMBER &&
        !consumed[last + 2] && yearToken.norm.length == YEAR_DIGITS && yearToken.norm.all(Char::isAsciiDigit)
    ) {
        year = yearToken.norm.toInt()
        last += 2
        excluded[last] = true
    }
    excluded[numberIndex] = true
    val day = number.norm.toIntOrNull() ?: return DateAttempt(first, last, null)
    val date = if (year != null) explicitDate(year, month.value, day, today) else nearestDate(month.value, day, today)
    return DateAttempt(first, last, date)
}

private fun isRealDate(year: Int, month: Int, day: Int) =
    month in 1..MONTHS_IN_YEAR && day in 1..YearMonth(year, month).numberOfDays

private fun explicitDate(year: Int, month: Int, day: Int, today: LocalDate): LocalDate? =
    if (year in today.year - YEAR_WINDOW..today.year + YEAR_WINDOW && isRealDate(year, month, day)) {
        LocalDate(year, month, day)
    } else {
        null
    }

private fun nearestDate(month: Int, day: Int, today: LocalDate): LocalDate? =
    (today.year - 1..today.year + 1)
        .filter { isRealDate(it, month, day) }
        .map { LocalDate(it, month, day) }
        .minByOrNull { abs(it.toEpochDays().toLong() - today.toEpochDays().toLong()) }

private fun QuickEntryScan.slashDate(index: Int, today: LocalDate): DateAttempt? {
    val norm = tokens[index].norm
    if ('/' !in norm) return null
    excluded[index] = true
    val previous = tokens.getOrNull(index - 1)
    val partOfInstallment = previous != null && previous.kind == TokenKind.WORD &&
        previous.norm in words.installmentNouns
    if (partOfInstallment) return null
    return DateAttempt(index, index, parseSlashDate(norm, today))
}

private fun parseSlashDate(norm: String, today: LocalDate): LocalDate? {
    val parts = norm.split('/')
    if (parts.size !in 2..3 || parts.any { it.isEmpty() || !it.all(Char::isAsciiDigit) }) return null
    if (parts[0].length > MAX_PART_DIGITS || parts[1].length > MAX_PART_DIGITS) return null
    val day = parts[0].toInt()
    val month = parts[1].toInt()
    if (parts.size == 2) return nearestDate(month, day, today)
    val year = when (parts[2].length) {
        YEAR_DIGITS -> parts[2].toInt()
        SHORT_YEAR_DIGITS -> SHORT_YEAR_BASE + parts[2].toInt()
        else -> return null
    }
    return explicitDate(year, month, day, today)
}
