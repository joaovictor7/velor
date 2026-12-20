package app.velor.core.designsystem.component.money

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.money_hidden
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import app.velor.core.designsystem.util.HIDDEN_AMOUNT
import app.velor.core.designsystem.util.formatMoney
import org.jetbrains.compose.resources.stringResource

/**
 * An amount in [currencyCode] (ISO 4217). While values are hidden it shows "••••" with no currency.
 */
@Composable
fun MoneyText(
    modifier: Modifier = Modifier,
    cents: Long,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    type: MoneyType = MoneyType.Neutral,
    variant: TextVariant = TextVariant.Amount,
    showSign: Boolean = false,
    color: Color = Color.Unspecified,
    textAlign: TextAlign? = null,
) {
    val colors = VelorTheme.colors
    val typeColor = when (type) {
        MoneyType.Income -> colors.flowIncome
        MoneyType.Expense, MoneyType.Neutral -> colors.ink
        MoneyType.Muted -> colors.muted
    }
    val hidden = LocalPrivacy.current
    val hiddenLabel = stringResource(Res.string.money_hidden)
    Text(
        modifier = if (hidden) modifier.clearAndSetSemantics { contentDescription = hiddenLabel } else modifier,
        text = if (hidden) HIDDEN_AMOUNT else formatMoney(cents, currencyCode, showSign),
        variant = variant,
        color = if (color == Color.Unspecified) typeColor else color,
        textAlign = textAlign,
        maxLines = 1,
        shrinkToFit = true,
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column {
            MoneyText(cents = 163425, variant = TextVariant.AmountLarge)
            MoneyText(cents = 163425, currencyCode = "USD", variant = TextVariant.AmountLarge)
            MoneyText(cents = -123456789, currencyCode = "CHF", type = MoneyType.Expense, showSign = true)
            MoneyText(cents = 450000, currencyCode = "EUR", type = MoneyType.Income, showSign = true)
            MoneyText(cents = 450000, type = MoneyType.Income, showSign = true)
            MoneyText(cents = -4990, type = MoneyType.Expense, showSign = true)
            MoneyText(cents = -4990, type = MoneyType.Muted, variant = TextVariant.AmountSmall)
            CompositionLocalProvider(LocalPrivacy provides true) {
                MoneyText(cents = 163425)
            }
        }
    }
}
