package app.velor.core.designsystem.component.currency

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.currency_others_description
import app.velor.core.designsystem.resources.currency_others_outside_total
import app.velor.core.designsystem.resources.ic_account_international
import app.velor.core.designsystem.resources.money_hidden
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.HIDDEN_AMOUNT
import app.velor.core.designsystem.util.currencySymbol
import app.velor.core.designsystem.util.formatMoney
import app.velor.core.domain.finance.rule.CurrencyAmount
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private const val NO_BREAK_SPACE = "\u00A0"
private const val TAG_ALPHA = 0.1f

/**
 * The balances in other currencies on the hero, with a globe and "outside the total": one tag per [amounts] item,
 * wrapping to more lines when needed; nothing is drawn for an empty list. While values are hidden each tag shows only
 * the symbol and "••••", and the description read by screen readers carries no value. The whole row is one element,
 * and a button when [onClick] is set, with at least 48 of height to touch.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OtherCurrencies(
    modifier: Modifier = Modifier,
    amounts: List<CurrencyAmount>,
    onClick: (() -> Unit)? = null,
) {
    if (amounts.isEmpty()) return
    val colors = VelorTheme.colors
    val hidden = LocalPrivacy.current
    val hiddenLabel = stringResource(Res.string.money_hidden)
    val shape = RoundedCornerShape(VelorTheme.radius.small)
    val tags = amounts.map { amount ->
        if (hidden) {
            currencySymbol(amount.currency) + NO_BREAK_SPACE + HIDDEN_AMOUNT
        } else {
            formatMoney(amount.cents, amount.currency)
        }
    }
    val spoken = amounts.map { amount ->
        if (hidden) {
            currencySymbol(amount.currency) + NO_BREAK_SPACE + hiddenLabel
        } else {
            formatMoney(amount.cents, amount.currency)
        }
    }
    val description = stringResource(Res.string.currency_others_description, spoken.joinToString(", "))
    FlowRow(
        modifier = modifier
            .then(if (onClick != null) Modifier.clickable(role = Role.Button, onClick = onClick) else Modifier)
            .clearAndSetSemantics { contentDescription = description }
            .heightIn(min = if (onClick != null) VelorTheme.sizing.controlMd else VelorTheme.sizing.controlXs),
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs, Alignment.CenterVertically),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            modifier = Modifier.size(VelorTheme.sizing.iconSm),
            painter = painterResource(Res.drawable.ic_account_international),
            contentDescription = null,
            tint = colors.heroMuted,
        )
        tags.forEach { tag ->
            Box(
                modifier = Modifier
                    .heightIn(min = VelorTheme.sizing.iconLg)
                    .background(colors.onHero.copy(alpha = TAG_ALPHA), shape)
                    .padding(horizontal = VelorTheme.spacing.xs),
                contentAlignment = Alignment.Center,
            ) {
                Text(text = tag, variant = TextVariant.AmountSmall, color = colors.onHero, maxLines = 1)
            }
        }
        Text(
            text = stringResource(Res.string.currency_others_outside_total),
            variant = TextVariant.Caption,
            color = colors.heroMuted,
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Box(modifier = Modifier.background(VelorTheme.colors.hero).padding(VelorTheme.spacing.md)) {
            OtherCurrencies(
                amounts = listOf(
                    CurrencyAmount(currency = "USD", cents = 210050),
                    CurrencyAmount(currency = "EUR", cents = 32000),
                    CurrencyAmount(currency = "CHF", cents = 123456789),
                ),
                onClick = {},
            )
        }
    }
}

@Composable
@PreviewLightDark
private fun HiddenPreview() {
    VelorTheme {
        Box(modifier = Modifier.background(VelorTheme.colors.hero).padding(VelorTheme.spacing.md)) {
            CompositionLocalProvider(LocalPrivacy provides true) {
                OtherCurrencies(
                    amounts = listOf(
                        CurrencyAmount(currency = "USD", cents = 210050),
                        CurrencyAmount(currency = "EUR", cents = 32000),
                    ),
                )
            }
        }
    }
}
