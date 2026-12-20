package app.velor.core.designsystem.component.ledger

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ledger_today_balance
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import org.jetbrains.compose.resources.stringResource

private val dividerPadding = PaddingValues(
    start = tableRowHorizontalPadding,
    top = VelorTheme.spacing.xs,
    end = tableRowHorizontalPadding + tableColumnGap + tablePayColumn,
    bottom = VelorTheme.spacing.xs,
)

/**
 * The "today" mark of the ledger table, to be used as an item or `stickyHeader` of [LedgerTable] in place of the day
 * header of today. With [balanceCents] the balance sits at the right edge of the amount column; it follows the privacy
 * mode.
 */
@Composable
fun LedgerTableTodayDivider(
    modifier: Modifier = Modifier,
    label: String,
    balanceCents: Long? = null,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
) {
    TodayDivider(
        modifier = modifier.background(VelorTheme.colors.surface),
        label = label,
        contentPadding = dividerPadding,
        trailing = if (balanceCents != null) {
            {
                Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
                    Text(
                        text = stringResource(Res.string.ledger_today_balance),
                        variant = TextVariant.MonoCaption,
                        color = VelorTheme.colors.muted,
                    )
                    MoneyText(
                        cents = balanceCents,
                        currencyCode = currencyCode,
                        type = MoneyType.Muted,
                        variant = TextVariant.MonoCaption,
                    )
                }
            }
        } else {
            null
        },
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        LedgerTableTodayDivider(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            label = "Hoje · sex 18",
            balanceCents = 163425,
        )
    }
}
