package app.velor.feature.accounts.presentation.ui.component

import androidx.compose.runtime.Composable
import app.velor.core.common.extension.fromDateToString
import app.velor.core.designsystem.component.account.AccountTrend
import app.velor.core.designsystem.component.account.AccountWeight
import app.velor.core.designsystem.component.chart.enums.DeltaTrend
import app.velor.core.designsystem.util.formatMoney
import app.velor.feature.accounts.presentation.mapper.AccountItem
import app.velor.feature.accounts.resources.Res
import app.velor.feature.accounts.resources.account_trend_down
import app.velor.feature.accounts.resources.account_trend_up
import app.velor.feature.accounts.resources.account_weight_description
import app.velor.feature.accounts.resources.account_weight_description_small
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource
import kotlin.math.abs

@Composable
internal fun AccountItem.weight(): AccountWeight? {
    val share = share ?: return null
    val label = if (share.belowOnePercent) BELOW_ONE_LABEL else "${share.percent}%"
    return AccountWeight(
        fraction = share.fraction,
        label = label,
        description = stringResource(
            if (share.belowOnePercent) {
                Res.string.account_weight_description_small
            } else {
                Res.string.account_weight_description
            },
            label,
        ),
    )
}

@Composable
internal fun AccountItem.trend(forecastDate: LocalDate?): AccountTrend? =
    forecastChangeCents?.let { trendOf(it, forecastDate, currency) }

@Composable
internal fun trendOf(changeCents: Long, forecastDate: LocalDate?, currencyCode: String): AccountTrend {
    val text = formatMoney(abs(changeCents), currencyCode)
    return AccountTrend(
        text = text,
        trend = if (changeCents > 0L) DeltaTrend.Up else DeltaTrend.Down,
        description = stringResource(
            if (changeCents > 0L) Res.string.account_trend_up else Res.string.account_trend_down,
            text,
            forecastDate?.fromDateToString("dd/MM").orEmpty(),
        ),
    )
}

private const val BELOW_ONE_LABEL = "<1%"
