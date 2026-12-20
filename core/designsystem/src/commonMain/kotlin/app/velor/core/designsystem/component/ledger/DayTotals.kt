package app.velor.core.designsystem.component.ledger

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import app.velor.core.designsystem.component.currency.CurrencyAmount
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.money_hidden
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.HIDDEN_AMOUNT
import app.velor.core.designsystem.util.formatMoney
import org.jetbrains.compose.resources.stringResource

private const val TOTALS_SEPARATOR = " · "

internal fun dayTotalsText(totalCents: Long?, currencyCode: String, others: List<CurrencyAmount>): String? =
    buildList {
        if (totalCents != null) add(formatMoney(totalCents, currencyCode, showPlus = true))
        others.forEach { add(formatMoney(it.cents, it.currencyCode, showPlus = true)) }
    }.joinToString(TOTALS_SEPARATOR).ifEmpty { null }

@Composable
internal fun DayTotals(
    modifier: Modifier = Modifier,
    totalCents: Long?,
    currencyCode: String,
    others: List<CurrencyAmount>,
) {
    if (others.isEmpty()) {
        if (totalCents != null) {
            MoneyText(
                modifier = modifier,
                cents = totalCents,
                currencyCode = currencyCode,
                type = MoneyType.Muted,
                variant = TextVariant.MonoCaption,
                showSign = true,
            )
        }
        return
    }
    val text = dayTotalsText(totalCents, currencyCode, others) ?: return
    val hidden = LocalPrivacy.current
    val hiddenLabel = stringResource(Res.string.money_hidden)
    Text(
        modifier = if (hidden) modifier.clearAndSetSemantics { contentDescription = hiddenLabel } else modifier,
        text = if (hidden) HIDDEN_AMOUNT else text,
        variant = TextVariant.MonoCaption,
        color = VelorTheme.colors.muted,
        textAlign = TextAlign.End,
    )
}
