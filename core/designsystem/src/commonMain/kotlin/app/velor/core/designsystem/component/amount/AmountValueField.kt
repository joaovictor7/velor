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
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.currency.CurrencyField
import app.velor.core.designsystem.component.field.FieldError
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.amount_entry_sign
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import app.velor.core.domain.finance.model.AmountInput
import org.jetbrains.compose.resources.stringResource

private const val DISABLED_ALPHA = 0.4f
private const val SIGN = "\u00B1"
private val signInset = VelorTheme.spacing.xxs

/**
 * An amount typed in a form with the system keyboard, in a bordered box that matches `CurrencyField` so both sit on
 * the same row, muted while it is zero. The visible label belongs to the screen (`Field`); [label] is only spoken.
 * With [signed] a "±" inside the box flips the sign, which the "-" of a keyboard also does. [showCurrency] false
 * drops the symbol of [currencyCode], for narrow places that already show it. With [error] the border turns to the
 * error colour and the text is drawn under the field unless [showError] is false. A [AmountInput.prefilled] value is
 * masked while values are hidden, also for screen readers.
 */
@Composable
fun AmountValueField(
    modifier: Modifier = Modifier,
    label: String,
    amount: AmountInput,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    showCurrency: Boolean = true,
    signed: Boolean = false,
    error: String? = null,
    showError: Boolean = true,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Done,
    onAmountChange: (AmountInput) -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    val masked = LocalPrivacy.current && amount.prefilled
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs)) {
        BasicAmountField(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(if (enabled) 1f else DISABLED_ALPHA)
                .semantics { error?.let { error(it) } },
            label = label,
            amount = amount,
            currencyCode = currencyCode,
            textStyle = VelorTheme.typography.amount.copy(
                color = if (amount.magnitudeCents == 0L && !masked) colors.muted else colors.ink,
            ),
            showCurrency = showCurrency,
            signed = signed,
            enabled = enabled,
            imeAction = imeAction,
            onAmountChange = onAmountChange,
        ) { innerTextField ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = VelorTheme.sizing.controlMd)
                    .background(colors.surface, shape)
                    .border(VelorTheme.stroke.hairline, if (error != null) colors.expense else colors.line, shape)
                    .padding(start = VelorTheme.spacing.sm, end = if (signed) signInset else VelorTheme.spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(modifier = Modifier.weight(1f)) { innerTextField() }
                if (signed) SignButton(enabled = enabled, onClick = { onAmountChange(amount.toggleSign()) })
            }
        }
        if (error != null && showError) FieldError(text = error)
    }
}

@Composable
private fun SignButton(enabled: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(VelorTheme.radius.large - signInset)
    val description = stringResource(Res.string.amount_entry_sign)
    Box(
        modifier = Modifier
            .size(VelorTheme.sizing.controlMd - signInset * 2)
            .clip(shape)
            .background(VelorTheme.colors.surface2, shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .clearAndSetSemantics { contentDescription = description },
        contentAlignment = Alignment.Center,
    ) {
        Text(text = SIGN, variant = TextVariant.Amount)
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
                    onAmountChange = {},
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
                AmountValueField(
                    modifier = Modifier.weight(1f),
                    label = "Saldo inicial",
                    amount = AmountInput(magnitudeCents = 5000, negative = true),
                    signed = true,
                    onAmountChange = {},
                )
                AmountValueField(
                    modifier = Modifier.weight(1f),
                    label = "Saldo inicial",
                    amount = AmountInput(negative = true),
                    signed = true,
                    onAmountChange = {},
                )
            }
            AmountValueField(
                label = "Saldo inicial",
                amount = AmountInput(),
                error = "Informe o saldo",
                onAmountChange = {},
            )
            AmountValueField(
                modifier = Modifier.width(VelorTheme.sizing.controlLg * 3),
                label = "Saldo inicial",
                amount = AmountInput(magnitudeCents = 123456789),
                currencyCode = "CHF",
                onAmountChange = {},
            )
            CompositionLocalProvider(LocalPrivacy provides true) {
                AmountValueField(
                    label = "Saldo inicial",
                    amount = AmountInput(magnitudeCents = 120000, prefilled = true),
                    onAmountChange = {},
                )
            }
        }
    }
}
