package app.velor.core.designsystem.component.amount

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.currency.CurrencyField
import app.velor.core.designsystem.component.field.FieldError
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
import app.velor.core.designsystem.util.formatAmountInput
import app.velor.core.domain.finance.model.AmountInput
import org.jetbrains.compose.resources.stringResource

private const val DISABLED_ALPHA = 0.4f

/**
 * An amount typed in a form, in a bordered box that matches `CurrencyField` so both sit on the same row: only the
 * value, signed ("−" also while it is "−0") and with the symbol of [currencyCode], in one line that shrinks instead
 * of clipping; muted while it is zero. The visible label belongs to the screen (`Field`); [label] is only spoken.
 * Tap it to type with an [AmountKeypad] that the screen controls. With [error] the border turns to the error colour
 * and the text is drawn under the field unless [showError] is false. A [AmountInput.prefilled] value is masked while
 * values are hidden, also for screen readers.
 */
@Composable
fun AmountValueField(
    modifier: Modifier = Modifier,
    label: String,
    amount: AmountInput,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    error: String? = null,
    showError: Boolean = true,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    val masked = LocalPrivacy.current && amount.prefilled
    val text = if (masked) HIDDEN_AMOUNT else formatAmountInput(amount, currencyCode)
    val spoken = stringResource(
        Res.string.field_value_description,
        label,
        if (masked) stringResource(Res.string.money_hidden) else text,
    )
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .heightIn(min = VelorTheme.sizing.controlMd)
                .clip(shape)
                .background(colors.surface, shape)
                .border(VelorTheme.stroke.hairline, if (error != null) colors.expense else colors.line, shape)
                .pointerInteraction(shape = shape, enabled = enabled)
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .clearAndSetSemantics {
                    contentDescription = spoken
                    error?.let { error(it) }
                }
                .padding(horizontal = VelorTheme.spacing.md, vertical = VelorTheme.spacing.xs),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(
                modifier = Modifier.fillMaxWidth(),
                text = text,
                variant = TextVariant.Amount,
                color = if (amount.magnitudeCents == 0L && !masked) colors.muted else colors.ink,
                textAlign = TextAlign.Start,
                maxLines = 1,
                shrinkToFit = true,
            )
        }
        if (error != null && showError) FieldError(text = error)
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
            Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
                CurrencyField(modifier = Modifier.weight(1f), label = "Moeda", currencyCode = "USD", onClick = {})
                AmountValueField(
                    modifier = Modifier.weight(1f),
                    label = "Saldo inicial",
                    amount = AmountInput(magnitudeCents = 120000),
                    currencyCode = "USD",
                    onClick = {},
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
                AmountValueField(
                    modifier = Modifier.weight(1f),
                    label = "Saldo inicial",
                    amount = AmountInput(magnitudeCents = 5000, negative = true),
                    onClick = {},
                )
                AmountValueField(
                    modifier = Modifier.weight(1f),
                    label = "Saldo inicial",
                    amount = AmountInput(negative = true),
                    onClick = {},
                )
            }
            AmountValueField(
                label = "Saldo inicial",
                amount = AmountInput(),
                error = "Informe o saldo",
                onClick = {},
            )
            AmountValueField(
                modifier = Modifier.width(VelorTheme.sizing.controlLg * 3),
                label = "Saldo inicial",
                amount = AmountInput(magnitudeCents = 123456789),
                currencyCode = "CHF",
                onClick = {},
            )
            CompositionLocalProvider(LocalPrivacy provides true) {
                AmountValueField(
                    label = "Saldo inicial",
                    amount = AmountInput(magnitudeCents = 120000, prefilled = true),
                    onClick = {},
                )
            }
        }
    }
}
