package app.velor.core.designsystem.component.ledger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.currency.CurrencyAmount
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE

private val headerHorizontalPadding = VelorTheme.spacing.xxs
private val headerTopPadding = VelorTheme.spacing.md
private val headerBottomPadding = VelorTheme.spacing.xs

@Composable
fun DayHeader(
    modifier: Modifier = Modifier,
    label: String,
    totalCents: Long? = null,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    otherTotals: List<CurrencyAmount> = emptyList(),
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    start = headerHorizontalPadding,
                    end = headerHorizontalPadding,
                    top = headerTopPadding,
                    bottom = headerBottomPadding,
                ),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(modifier = Modifier.dayHeaderLabel(), text = label, variant = TextVariant.Kicker)
            DayTotals(totalCents = totalCents, currencyCode = currencyCode, others = otherTotals)
        }
        Divider()
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column {
            DayHeader(label = "Sex 18", totalCents = -39792)
            DayHeader(label = "Qui 17")
            DayHeader(label = "Compras de novembro", totalCents = -12_345_678)
            DayHeader(
                label = "Qua 16",
                totalCents = -4500,
                otherTotals = listOf(CurrencyAmount(cents = 12050, currencyCode = "USD")),
            )
            DayHeader(label = "Ter 15", otherTotals = listOf(CurrencyAmount(cents = -9900, currencyCode = "EUR")))
        }
    }
}
