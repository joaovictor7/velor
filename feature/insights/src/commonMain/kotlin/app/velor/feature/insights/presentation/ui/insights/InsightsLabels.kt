package app.velor.feature.insights.presentation.ui.insights

import androidx.compose.runtime.Composable
import app.velor.core.designsystem.component.chart.enums.DeltaTrend
import app.velor.core.designsystem.util.fullMonthName
import app.velor.core.designsystem.util.shortMonthName
import app.velor.core.domain.finance.rule.DateRange
import app.velor.core.domain.finance.rule.InsightsPeriod
import app.velor.core.domain.finance.rule.Variation
import app.velor.feature.insights.resources.Res
import app.velor.feature.insights.resources.insights_delta_down
import app.velor.feature.insights.resources.insights_delta_flat
import app.velor.feature.insights.resources.insights_delta_flat_description
import app.velor.feature.insights.resources.insights_delta_new
import app.velor.feature.insights.resources.insights_delta_new_description
import app.velor.feature.insights.resources.insights_delta_up
import app.velor.feature.insights.resources.insights_period_range
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs
import app.velor.core.designsystem.util.dayMonthText
import app.velor.core.designsystem.util.dayMonthYearText

@Composable
internal fun periodLabel(period: InsightsPeriod, range: DateRange): String = when (period) {
    InsightsPeriod.THIS_MONTH, InsightsPeriod.LAST_MONTH -> fullMonthName(range.end.month.ordinal + 1)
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
