package app.velor.core.designsystem.component.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.sp
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.sigla.enums.SiglaSize
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import app.velor.core.domain.finance.rule.CurrencyAmount
import kotlinx.datetime.LocalDate

private val headerHorizontalPadding = VelorTheme.spacing.xxs
private val headerTopPadding = VelorTheme.spacing.sm
private val headerBottomPadding = VelorTheme.spacing.xs
private val numberSize = 20.sp

/** Header of a group that is not a day, such as the purchases of another month. Opaque, for use in a `stickyHeader`. */
@Composable
fun DayHeader(
    modifier: Modifier = Modifier,
    label: String,
    totalCents: Long? = null,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    otherTotals: List<CurrencyAmount> = emptyList(),
) {
    HeaderRow(
        modifier = modifier,
        highlighted = false,
        heading = {
            Text(
                modifier = Modifier.dayHeaderLabel().semantics { heading() },
                text = label,
                variant = TextVariant.Label,
            )
        },
        amount = { DayTotals(totalCents = totalCents, currencyCode = currencyCode, others = otherTotals) },
    )
}

/**
 * Header of a day in a transaction list. Opaque, for use in a `stickyHeader`. [balanceCents], the current balance,
 * takes the place of the totals on the day of [today]. [showMonth] is for lists that span several months.
 */
@Composable
fun DayHeader(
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
    HeaderRow(
        modifier = modifier,
        highlighted = isToday,
        heading = {
            DayHeading(
                modifier = Modifier.dayHeaderLabel(),
                date = date,
                today = today,
                showMonth = showMonth,
                numberWidth = SiglaSize.Regular.size,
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
private fun HeaderRow(
    modifier: Modifier,
    highlighted: Boolean,
    heading: @Composable () -> Unit,
    amount: @Composable () -> Unit,
) {
    val colors = VelorTheme.colors
    Column(modifier = modifier.fillMaxWidth().background(colors.bg)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = headerHorizontalPadding,
                    end = headerHorizontalPadding,
                    top = headerTopPadding,
                    bottom = headerBottomPadding,
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            heading()
            amount()
        }
        if (highlighted) {
            Spacer(modifier = Modifier.fillMaxWidth().height(VelorTheme.stroke.regular).background(colors.primary))
        } else {
            Divider()
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    val today = LocalDate(2026, 12, 18)
    VelorTheme {
        Column {
            DayHeader(date = LocalDate(2026, 12, 19), today = today, totalCents = -11990)
            DayHeader(date = today, today = today, balanceCents = 27448461)
            DayHeader(date = LocalDate(2026, 12, 17), today = today)
            DayHeader(
                date = LocalDate(2026, 12, 2),
                today = today,
                totalCents = -4500,
                otherTotals = listOf(CurrencyAmount(currency = "USD", cents = 12050)),
            )
            DayHeader(date = LocalDate(2025, 11, 30), today = today, showMonth = true, totalCents = -39792)
            DayHeader(label = "Compras de novembro", totalCents = -12_345_678)
        }
    }
}
