package app.velor.core.designsystem.component.amount

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.flow.color
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.extension.pointerInteraction
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.field_value_description
import app.velor.core.designsystem.resources.money_hidden
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import app.velor.core.designsystem.util.HIDDEN_AMOUNT
import app.velor.core.designsystem.util.formatMoney
import app.velor.core.domain.finance.model.AmountInput
import org.jetbrains.compose.resources.stringResource

private const val LABEL_MAX_LINES = 2

/**
 * A second amount of a form, such as what arrived in the destination account of a transfer between currencies: the
 * ready [label] on the left and the magnitude of [amount] large on the right, in muted colour while it is zero. Tap
 * it to type with an [AmountKeypad] that the screen controls; [active] marks the one being typed with the transfer
 * colour. A [AmountInput.prefilled] value is masked while values are hidden, also for screen readers.
 */
@Composable
fun AmountField(
    modifier: Modifier = Modifier,
    label: String,
    amount: AmountInput,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    active: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    val masked = LocalPrivacy.current && amount.prefilled
    val hiddenLabel = stringResource(Res.string.money_hidden)
    val text = if (masked) HIDDEN_AMOUNT else formatMoney(amount.magnitudeCents, currencyCode)
    val spoken = stringResource(Res.string.field_value_description, label, if (masked) hiddenLabel else text)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = VelorTheme.sizing.controlLg)
            .clip(shape)
            .background(colors.surface, shape)
            .border(VelorTheme.stroke.regular, if (active) FlowType.Transfer.color() else colors.line, shape)
            .pointerInteraction(shape = shape)
            .clickable(role = Role.Button, onClick = onClick)
            .clearAndSetSemantics {
                contentDescription = spoken
                if (active) liveRegion = LiveRegionMode.Polite
            }
            .padding(horizontal = VelorTheme.spacing.md, vertical = VelorTheme.spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = label,
            variant = TextVariant.BodySmall,
            color = colors.muted,
            maxLines = LABEL_MAX_LINES,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = text,
            variant = TextVariant.AmountMedium,
            color = if (amount.magnitudeCents == 0L && !masked) colors.muted else colors.ink,
            textAlign = TextAlign.End,
            maxLines = 1,
            shrinkToFit = true,
        )
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            AmountField(
                label = "Entrou em Wise",
                amount = AmountInput(magnitudeCents = 10000),
                currencyCode = "USD",
                active = true,
                onClick = {},
            )
            AmountField(label = "Entrou em Inter", amount = AmountInput(), onClick = {})
            AmountField(
                label = "Entrou em Revolut",
                amount = AmountInput(magnitudeCents = 123456789),
                currencyCode = "CHF",
                onClick = {},
            )
            CompositionLocalProvider(LocalPrivacy provides true) {
                AmountField(
                    label = "Entrou em Wise",
                    amount = AmountInput(magnitudeCents = 10000, prefilled = true),
                    currencyCode = "USD",
                    onClick = {},
                )
            }
        }
    }
}
