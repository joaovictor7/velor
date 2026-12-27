package app.velor.feature.insights.presentation.ui.insights

import androidx.compose.runtime.Composable
import app.velor.core.designsystem.component.chart.enums.DeltaTrend
import app.velor.core.designsystem.util.fullMonthName
import app.velor.core.designsystem.util.monthInSentence
import app.velor.core.designsystem.util.monthNameWithYear
import app.velor.core.designsystem.util.shortMonthName
import app.velor.core.domain.finance.rule.DateRange
import app.velor.core.domain.finance.rule.InsightsPeriod
import app.velor.core.domain.finance.rule.Variation
import app.velor.feature.insights.presentation.ui.insights.viewmodel.InsightsData
import app.velor.feature.insights.resources.Res
import app.velor.feature.insights.resources.insights_compare
import app.velor.feature.insights.resources.insights_compare_none
import app.velor.feature.insights.resources.insights_delta_down
import app.velor.feature.insights.resources.insights_delta_flat
import app.velor.feature.insights.resources.insights_delta_flat_description
import app.velor.feature.insights.resources.insights_delta_new
import app.velor.feature.insights.resources.insights_delta_new_description
import app.velor.feature.insights.resources.insights_delta_up
import app.velor.feature.insights.resources.insights_period_range
import app.velor.feature.insights.resources.insights_range
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.yearMonth
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import app.velor.core.designsystem.util.dayMonthText
import app.velor.core.designsystem.util.dayMonthYearText

@Composable
internal fun periodLabel(period: InsightsPeriod, range: DateRange, today: LocalDate): String = when (period) {
    InsightsPeriod.MONTH -> monthLabel(range.end.yearMonth, today)
    InsightsPeriod.LAST_THREE_MONTHS -> stringResource(
        Res.string.insights_period_range,
        shortMonthName(range.start.month.ordinal + 1),
        shortMonthName(range.end.month.ordinal + 1),
    )
    InsightsPeriod.THIS_YEAR -> range.end.year.toString()
    InsightsPeriod.CUSTOM -> stringResource(
        Res.string.insights_period_range,
        dayMonthText(range.start),
        dayMonthText(range.end),
    )
}

/** The full month name on its own, with the year when it is not the one of [today]. */
@Composable
internal fun monthLabel(month: YearMonth, today: LocalDate): String {
    val name = fullMonthName(month.month.ordinal + 1)
    return if (month.year == today.year) name else monthNameWithYear(name, month.year)
}

@Composable
internal fun Variation.label(): String? = when (this) {
    Variation.None -> null
    Variation.Flat -> stringResource(Res.string.insights_delta_flat)
    Variation.New -> stringResource(Res.string.insights_delta_new)
    is Variation.Change -> "${abs(percent)}%"
}

@Composable
internal fun Variation.description(previous: DateRange): String? {
    val start = dayMonthYearText(previous.start, shortYear = true)
    val end = dayMonthYearText(previous.end, shortYear = true)
    return when (this) {
        Variation.None -> null
        Variation.Flat -> stringResource(Res.string.insights_delta_flat_description, start, end)
        Variation.New -> stringResource(Res.string.insights_delta_new_description, start, end)
        is Variation.Change -> stringResource(
            if (percent > 0) Res.string.insights_delta_up else Res.string.insights_delta_down,
            "${abs(percent)}%",
            start,
            end,
        )
    }
}

internal fun Variation.trend(): DeltaTrend = when {
    this is Variation.Change && percent > 0 -> DeltaTrend.Up
    this is Variation.Change -> DeltaTrend.Down
    else -> DeltaTrend.Flat
}

@Composable
internal fun compareText(data: InsightsData): String {
    val ranges = listOf(data.range, data.previousRange)
    val withYear = ranges.flatMap { listOf(it.start.year, it.end.year) }.distinct().size > 1
    if (ranges.all { it.isWholeMonth }) {
        val previous = monthInSentence(data.previousRange.end.yearMonth, showYear = withYear)
        return if (data.hasPrevious) {
            stringResource(
                Res.string.insights_compare,
                monthInSentence(data.range.end.yearMonth, showYear = withYear),
                previous,
            )
        } else {
            stringResource(Res.string.insights_compare_none, previous)
        }
    }
    return if (data.hasPrevious) {
        stringResource(
            Res.string.insights_compare,
            rangeText(data.range, withYear),
            rangeText(data.previousRange, withYear),
        )
    } else {
        stringResource(Res.string.insights_compare_none, rangeText(data.previousRange, withYear))
    }
}

private val DateRange.isWholeMonth
    get() = start == end.yearMonth.firstDay && end == end.yearMonth.lastDay

@Composable
private fun rangeText(range: DateRange, withYear: Boolean): String = stringResource(
    Res.string.insights_range,
    if (withYear) dayMonthYearText(range.start, shortYear = true) else dayMonthText(range.start),
    if (withYear) dayMonthYearText(range.end, shortYear = true) else dayMonthText(range.end),
)
