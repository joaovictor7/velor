package app.velor.core.designsystem.util

import androidx.compose.runtime.Composable
import app.velor.core.designsystem.resources.Res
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
import app.velor.core.designsystem.resources.month_short_1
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
fun dayLabel(date: LocalDate): String = "${shortWeekdayName(date.dayOfWeek)} ${date.day.toString().padStart(2, '0')}"

/** Day and short month ("28 nov"), for rows whose header does not say the date. */
@Composable
fun dayShortMonthLabel(date: LocalDate): String =
    "${date.day} ${shortMonthName(date.month.ordinal + 1).lowercase()}"

/** [dayLabel] with the month, and the year when it is not [currentYear]; for lists that span several months. */
@Composable
fun dayMonthLabel(date: LocalDate, currentYear: Int): String {
    val base = "${dayLabel(date)} ${shortMonthName(date.month.ordinal + 1).lowercase()}"
    return if (date.year == currentYear) base else "$base ${date.year}"
}

@Composable
fun todayLabel(date: LocalDate): String = stringResource(Res.string.ledger_today_day, dayLabel(date).lowercase())
