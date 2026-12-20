package app.velor.core.designsystem.component.currency

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.divider.Divider
import app.velor.core.designsystem.component.money.MoneyText
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.theme.VelorTheme

private val headerHorizontalPadding = VelorTheme.spacing.xxs
private val headerTopPadding = VelorTheme.spacing.lg
private val headerBottomPadding = VelorTheme.spacing.xs

/**
 * Title of a group of accounts in one currency: the symbol tile, the name of the currency and, when [totalCents] is
 * set, the total of the group. A heading for screen readers. With [hidden] the total shows "••••".
 */
@Composable
fun CurrencyGroupHeader(
    modifier: Modifier = Modifier,
    currencyCode: String,
    totalCents: Long? = null,
    hidden: Boolean = LocalPrivacy.current,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = headerHorizontalPadding, end = headerHorizontalPadding, top = headerTopPadding)
                .padding(bottom = headerBottomPadding)
                .semantics(mergeDescendants = true) { heading() },
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            CurrencyTile(
                code = currencyCode,
                minWidth = VelorTheme.sizing.controlSm,
                minHeight = VelorTheme.sizing.iconLg,
            )
            Text(modifier = Modifier.weight(1f), text = currencyName(currencyCode), variant = TextVariant.Kicker)
            if (totalCents != null) {
                CompositionLocalProvider(LocalPrivacy provides hidden) {
                    MoneyText(cents = totalCents, currencyCode = currencyCode, variant = TextVariant.AmountSmall)
                }
            }
        }
        Divider()
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(modifier = Modifier.padding(VelorTheme.spacing.md)) {
            CurrencyGroupHeader(currencyCode = "USD", totalCents = 210050)
            CurrencyGroupHeader(currencyCode = "EUR", totalCents = -32000, hidden = true)
            CurrencyGroupHeader(currencyCode = "CHF")
        }
    }
}
