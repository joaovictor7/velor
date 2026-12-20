package app.velor.core.designsystem.component.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text as MaterialText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import app.velor.core.designsystem.component.currency.CurrencyAmount
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ledger_today_marker
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import org.jetbrains.compose.resources.stringResource

private val dayHeaderHeight = VelorTheme.sizing.controlSm
private val dayHeaderGap = VelorTheme.spacing.sm
private val markerRadius = VelorTheme.radius.small
private val markerHorizontalPadding = VelorTheme.spacing.xs
private val markerVerticalPadding = VelorTheme.spacing.xxs

/** Day separator of the ledger table; opaque so it can be used in a `stickyHeader`. */
@Composable
fun LedgerTableDayHeader(
    modifier: Modifier = Modifier,
    label: String,
    today: Boolean = false,
    totalCents: Long? = null,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    otherTotals: List<CurrencyAmount> = emptyList(),
) {
    val colors = VelorTheme.colors
    Column(modifier = modifier.fillMaxWidth().background(if (today) colors.surface2 else colors.surface)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = dayHeaderHeight)
                .padding(horizontal = tableRowHorizontalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(dayHeaderGap),
        ) {
            MaterialText(
                modifier = Modifier.dayHeaderLabel(),
                text = label.uppercase(),
                style = VelorTheme.typography.monoCaption.copy(
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = 0.06.em,
                ),
                color = if (today) colors.ink else colors.muted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (today) {
                MaterialText(
                    modifier = Modifier
                        .background(colors.primary, RoundedCornerShape(markerRadius))
                        .padding(horizontal = markerHorizontalPadding, vertical = markerVerticalPadding),
                    text = stringResource(Res.string.ledger_today_marker).uppercase(),
                    style = VelorTheme.typography.monoSmall.copy(
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.12.em,
                    ),
                    color = colors.onPrimary,
                    maxLines = 1,
                )
            }
            Box(modifier = Modifier.weight(1f))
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
            LedgerTableDayHeader(label = "Sex 18 dez", today = true, totalCents = -39792)
            LedgerTableDayHeader(label = "Qui 17 dez", totalCents = 450000)
            LedgerTableDayHeader(label = "Compras de novembro", totalCents = -21740)
            LedgerTableDayHeader(
                label = "Qua 16 dez",
                totalCents = -4500,
                otherTotals = listOf(
                    CurrencyAmount(cents = 12050, currencyCode = "USD"),
                    CurrencyAmount(cents = -9900, currencyCode = "EUR"),
                ),
            )
            LedgerTableDayHeader(
                label = "Ter 15 dez",
                otherTotals = listOf(CurrencyAmount(cents = 12050, currencyCode = "CHF")),
            )
        }
    }
}
