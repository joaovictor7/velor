package app.velor.core.designsystem.util

import androidx.compose.runtime.Composable
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.date_day_month
import app.velor.core.designsystem.resources.date_day_month_short_year
import app.velor.core.designsystem.resources.date_day_month_year
import app.velor.core.designsystem.resources.day_today
import app.velor.core.designsystem.resources.day_tomorrow
import app.velor.core.designsystem.resources.day_yesterday
import app.velor.core.designsystem.resources.ledger_today_day
import app.velor.core.designsystem.resources.month_full_1
import app.velor.core.designsystem.resources.month_full_2
import app.velor.core.designsystem.resources.month_full_3
import app.velor.core.designsystem.resources.month_full_4
import app.velor.core.designsystem.resources.month_full_5
import app.velor.core.designsystem.resources.month_full_6
import app.velor.core.designsystem.resources.month_full_7
import app.velor.core.designsystem.resources.month_full_8
import app.velor.core.designsystem.resources.month_full_9
import app.velor.core.designsystem.resources.month_full_10
import app.velor.core.designsystem.resources.month_full_11
import app.velor.core.designsystem.resources.month_full_12
import app.velor.core.designsystem.resources.month_in_sentence
import app.velor.core.designsystem.resources.month_short_1
import app.velor.core.designsystem.resources.month_short_in_text
import app.velor.core.designsystem.resources.month_short_10
import app.velor.core.designsystem.resources.month_short_11
import app.velor.core.designsystem.resources.month_short_12
import app.velor.core.designsystem.resources.month_short_2
import app.velor.core.designsystem.resources.month_short_3
import app.velor.core.designsystem.resources.month_short_4
import app.velor.core.designsystem.resources.month_short_5
import app.velor.core.designsystem.resources.month_short_6
import app.velor.core.designsystem.resources.month_short_7
import app.velor.core.designsystem.resources.month_short_8
import app.velor.core.designsystem.resources.month_short_9
import app.velor.core.designsystem.resources.month_with_year
import app.velor.core.designsystem.resources.weekday_full_fri
import app.velor.core.designsystem.resources.weekday_full_mon
import app.velor.core.designsystem.resources.weekday_full_sat
import app.velor.core.designsystem.resources.weekday_full_sun
import app.velor.core.designsystem.resources.weekday_full_thu
import app.velor.core.designsystem.resources.weekday_full_tue
import app.velor.core.designsystem.resources.weekday_full_wed
import app.velor.core.designsystem.resources.weekday_short_fri
import app.velor.core.designsystem.resources.weekday_short_mon
import app.velor.core.designsystem.resources.weekday_short_sat
import app.velor.core.designsystem.resources.weekday_short_sun
import app.velor.core.designsystem.resources.weekday_short_thu
import app.velor.core.designsystem.resources.weekday_short_tue
import app.velor.core.designsystem.resources.weekday_short_wed
import kotlinx.datetime.DayOfWeek
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.daysUntil
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.getStringArray
import org.jetbrains.compose.resources.stringArrayResource
import org.jetbrains.compose.resources.stringResource

@Composable
fun shortMonthName(month: Int): String = stringResource(
    when (month) {
        1 -> Res.string.month_short_1
        2 -> Res.string.month_short_2
        3 -> Res.string.month_short_3
        4 -> Res.string.month_short_4
        5 -> Res.string.month_short_5
        6 -> Res.string.month_short_6
        7 -> Res.string.month_short_7
        8 -> Res.string.month_short_8
        9 -> Res.string.month_short_9
        10 -> Res.string.month_short_10
        11 -> Res.string.month_short_11
        else -> Res.string.month_short_12
    }
)

@Composable
fun fullMonthName(month: Int): String = stringResource(
    when (month) {
        1 -> Res.string.month_full_1
        2 -> Res.string.month_full_2
        3 -> Res.string.month_full_3
        4 -> Res.string.month_full_4
        5 -> Res.string.month_full_5
        6 -> Res.string.month_full_6
        7 -> Res.string.month_full_7
        8 -> Res.string.month_full_8
        9 -> Res.string.month_full_9
        10 -> Res.string.month_full_10
        11 -> Res.string.month_full_11
        else -> Res.string.month_full_12
    }
)

@Composable
fun monthYearLabel(month: YearMonth): String = "${shortMonthName(month.month.ordinal + 1).uppercase()} ${month.year}"

@Composable
fun shortWeekdayName(day: DayOfWeek): String = stringResource(
    when (day) {
        DayOfWeek.MONDAY -> Res.string.weekday_short_mon
        DayOfWeek.TUESDAY -> Res.string.weekday_short_tue
        DayOfWeek.WEDNESDAY -> Res.string.weekday_short_wed
        DayOfWeek.THURSDAY -> Res.string.weekday_short_thu
        DayOfWeek.FRIDAY -> Res.string.weekday_short_fri
        DayOfWeek.SATURDAY -> Res.string.weekday_short_sat
        DayOfWeek.SUNDAY -> Res.string.weekday_short_sun
    }
)

@Composable
fun fullWeekdayName(day: DayOfWeek): String = stringResource(
    when (day) {
        DayOfWeek.MONDAY -> Res.string.weekday_full_mon
        DayOfWeek.TUESDAY -> Res.string.weekday_full_tue
        DayOfWeek.WEDNESDAY -> Res.string.weekday_full_wed
        DayOfWeek.THURSDAY -> Res.string.weekday_full_thu
        DayOfWeek.FRIDAY -> Res.string.weekday_full_fri
        DayOfWeek.SATURDAY -> Res.string.weekday_full_sat
        DayOfWeek.SUNDAY -> Res.string.weekday_full_sun
    }
)

/** "Today", "Yesterday" or "Tomorrow", or null for the other days. */
@Composable
fun relativeDayName(date: LocalDate, today: LocalDate?): String? {
    val name = when (today?.daysUntil(date)) {
        -1 -> Res.string.day_yesterday
        0 -> Res.string.day_today
        1 -> Res.string.day_tomorrow
        else -> return null
    }
    return stringResource(name)
}

@Composable
fun dayLabel(date: LocalDate): String = "${shortWeekdayName(date.dayOfWeek)} ${date.day.toString().padStart(2, '0')}"

/** Day and short month ("28 nov"), for rows whose header does not say the date. */
@Composable
fun dayShortMonthLabel(date: LocalDate): String = "${date.day} ${shortMonthInText(date)}"

@Composable
private fun shortMonthInText(date: LocalDate): String {
    val name = shortMonthName(date.month.ordinal + 1)
    return stringResource(Res.string.month_short_in_text, name.lowercase(), name)
}

/** The short month of [date] inside a text, with the year when it is not [currentYear]. */
@Composable
fun monthAndYearInText(date: LocalDate, currentYear: Int): String {
    val month = shortMonthInText(date)
    return if (date.year == currentYear) month else "$month ${date.year}"
}

/** [dayLabel] with the month, and the year when it is not [currentYear]; for lists that span several months. */
@Composable
fun dayMonthLabel(date: LocalDate, currentYear: Int): String =
    "${dayLabel(date)} ${monthAndYearInText(date, currentYear)}"

@Composable
fun todayLabel(date: LocalDate): String = stringResource(Res.string.ledger_today_day, dayLabel(date).lowercase())

/** Day and month as the language writes them: "12/12" in Portuguese, "12 Dec" in English. */
@Composable
fun dayMonthText(date: LocalDate): String = stringResource(
    Res.string.date_day_month,
    *dateArguments(date, shortMonthName(date.month.ordinal + 1)),
)

/** [dayMonthText] with the year ("12/12/2026", "12 Dec 2026"); [shortYear] gives "12/12/26" in Portuguese. */
@Composable
fun dayMonthYearText(date: LocalDate, shortYear: Boolean = false): String = stringResource(
    if (shortYear) Res.string.date_day_month_short_year else Res.string.date_day_month_year,
    *dateArguments(date, shortMonthName(date.month.ordinal + 1)),
)

private fun dateArguments(date: LocalDate, monthName: String): Array<Any> = arrayOf(
    date.day.toString().padStart(2, '0'),
    (date.month.ordinal + 1).toString().padStart(2, '0'),
    monthName,
    date.day.toString(),
    date.year.toString(),
    (date.year % 100).toString().padStart(2, '0'),
)

/** The month inside a sentence ("in December" / "em dezembro"), with the year when [showYear]. */
@Composable
fun monthInSentence(month: YearMonth, showYear: Boolean = false): String {
    val name = stringArrayResource(Res.array.month_in_sentence)[month.month.ordinal]
    return if (showYear) stringResource(Res.string.month_with_year, name, month.year) else name
}

suspend fun monthInSentenceText(month: YearMonth, showYear: Boolean = false): String {
    val name = getStringArray(Res.array.month_in_sentence)[month.month.ordinal]
    return if (showYear) getString(Res.string.month_with_year, name, month.year) else name
}

/** A month name that is not inside a sentence ([fullMonthName]) with the year. */
@Composable
fun monthNameWithYear(name: String, year: Int): String = stringResource(Res.string.month_with_year, name, year)
