package app.velor.core.designsystem.component.amount

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.flow.color
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.flow.label
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.field_value_description
import app.velor.core.designsystem.resources.money_hidden
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import app.velor.core.designsystem.util.HIDDEN_AMOUNT
import app.velor.core.designsystem.util.formatAmountInput
import app.velor.core.designsystem.util.formatMoney
import app.velor.core.domain.finance.model.AmountInput
import org.jetbrains.compose.resources.stringResource

private const val MINUS_SIGN = "\u2212"
private const val PLUS_SIGN = "+"
private const val INACTIVE_ALPHA = 0.5f

/**
 * The amount being typed, large and centred. Without [flow] it shows [amount] as it is, signed. With [flow] the sign
 * and colour follow the movement type (expense "−", income "+", transfer none) and the magnitude is used, so the
 * [AmountInput] sign is ignored; a screen reader hears the type before the value. A [AmountInput.prefilled] value is
 * masked while values are hidden, also for screen readers. The symbol follows [currencyCode]. With [active] false
 * the amount is drawn faded, for the one that is not being typed; its semantics do not change.
 */
@Composable
fun AmountDisplay(
    modifier: Modifier = Modifier,
    amount: AmountInput,
    flow: FlowType? = null,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    active: Boolean = true,
) {
    val masked = LocalPrivacy.current && amount.prefilled
    val hiddenLabel = stringResource(Res.string.money_hidden)
    val text = when {
        masked -> HIDDEN_AMOUNT
        flow == null -> formatAmountInput(amount, currencyCode)
        else -> signOf(flow) + formatMoney(amount.magnitudeCents, currencyCode)
    }
    val spoken = when {
        masked -> hiddenLabel
        flow == null -> null
        else -> stringResource(Res.string.field_value_description, flow.label(), text)
    }
    Text(
        modifier = modifier.fillMaxWidth().alpha(if (active) 1f else INACTIVE_ALPHA).then(
            if (spoken != null) {
                Modifier.clearAndSetSemantics {
                    contentDescription = spoken
                    liveRegion = LiveRegionMode.Polite
                }
            } else {
                Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            },
        ),
        text = text,
        variant = TextVariant.AmountLarge,
        color = flow?.color() ?: Color.Unspecified,
        textAlign = TextAlign.Center,
        maxLines = 1,
        shrinkToFit = true,
    )
}

private fun signOf(flow: FlowType): String = when (flow) {
    FlowType.Expense -> MINUS_SIGN
    FlowType.Income -> PLUS_SIGN
    FlowType.Transfer -> ""
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
            AmountDisplay(amount = AmountInput(magnitudeCents = 123450, negative = true))
            AmountDisplay(amount = AmountInput(magnitudeCents = 123450), currencyCode = "CHF")
            FlowType.entries.forEach { AmountDisplay(amount = AmountInput(magnitudeCents = 123450), flow = it) }
            CompositionLocalProvider(LocalPrivacy provides true) {
                AmountDisplay(amount = AmountInput(magnitudeCents = 123450, prefilled = true), flow = FlowType.Expense)
            }
        }
    }
}
