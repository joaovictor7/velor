package app.velor.core.designsystem.component.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.sp
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import app.velor.core.domain.finance.rule.CurrencyAmount
import kotlinx.datetime.LocalDate

private val dayHeaderHeight = VelorTheme.sizing.controlMd
private val numberSize = 18.sp

/** Header of a group of the ledger table that is not a day; opaque so it can be used in a `stickyHeader`. */
@Composable
fun LedgerTableDayHeader(
    modifier: Modifier = Modifier,
    label: String,
    totalCents: Long? = null,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    otherTotals: List<CurrencyAmount> = emptyList(),
) {
    TableHeaderRow(
        modifier = modifier,
        highlighted = false,
        heading = {
            Text(
                modifier = Modifier.dayHeaderLabel().semantics { heading() },
                text = label,
                variant = TextVariant.Label,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        amount = { DayTotals(totalCents = totalCents, currencyCode = currencyCode, others = otherTotals) },
    )
}

/**
 * Header of a day in the ledger table; opaque so it can be used in a `stickyHeader`. [balanceCents], the current
 * balance, takes the place of the totals on the day of [today]. [showMonth] is for lists that span several months.
 */
@Composable
fun LedgerTableDayHeader(
    modifier: Modifier = Modifier,
    date: LocalDate,
    today: LocalDate?,
    showMonth: Boolean = false,
    totalCents: Long? = null,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    otherTotals: List<CurrencyAmount> = emptyList(),
    balanceCents: Long? = null,
) {
    val isToday = date == today
    TableHeaderRow(
        modifier = modifier,
        highlighted = isToday,
        heading = {
            DayHeading(
                modifier = Modifier.dayHeaderLabel(),
                date = date,
                today = today,
                showMonth = showMonth,
                numberWidth = tableSiglaColumn,
                numberSize = numberSize,
            )
        },
        amount = {
            DayHeaderAmount(
                balanceCents = balanceCents.takeIf { isToday },
                totals = { DayTotals(totalCents = totalCents, currencyCode = currencyCode, others = otherTotals) },
                currencyCode = currencyCode,
            )
        },
    )
}

@Composable
private fun TableHeaderRow(
    modifier: Modifier,
    highlighted: Boolean,
    heading: @Composable () -> Unit,
    amount: @Composable () -> Unit,
) {
    val colors = VelorTheme.colors
    Column(modifier = modifier.fillMaxWidth().background(if (highlighted) colors.surface2 else colors.surface)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = dayHeaderHeight)
                .padding(horizontal = tableRowHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            heading()
            amount()
        }
        Divider()
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    val today = LocalDate(2026, 12, 18)
    VelorTheme {
        Column {
            LedgerTableDayHeader(date = LocalDate(2026, 12, 19), today = today, totalCents = -11990)
            LedgerTableDayHeader(date = today, today = today, balanceCents = 27448461)
            LedgerTableDayHeader(date = LocalDate(2026, 12, 17), today = today)
            LedgerTableDayHeader(
                date = LocalDate(2026, 12, 2),
                today = today,
                totalCents = -4500,
                otherTotals = listOf(CurrencyAmount(currency = "USD", cents = 12050)),
            )
            LedgerTableDayHeader(
                date = LocalDate(2025, 11, 30),
                today = today,
                showMonth = true,
                totalCents = -39792,
            )
            LedgerTableDayHeader(label = "Compras de novembro", totalCents = -12_345_678)
        }
    }
}
