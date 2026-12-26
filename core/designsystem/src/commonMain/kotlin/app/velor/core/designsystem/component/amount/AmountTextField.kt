package app.velor.core.designsystem.component.amount

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.flow.color
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.flow.label
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import app.velor.core.domain.finance.model.AmountInput

internal const val PLUS_SIGN = "+"

/**
 * The main amount of an entry, large and centred, typed with the system keyboard. The sign and the colour follow
 * [flow] (expense "−", income "+", transfer none), and a screen reader hears the type before the value. Without
 * [flow] it hears [label] and the amount is signed: the "-" of a keyboard flips it. A [AmountInput.prefilled] value is
 * masked while values are hidden, also for screen readers.
 */
@Composable
fun AmountTextField(
    modifier: Modifier = Modifier,
    label: String,
    amount: AmountInput,
    flow: FlowType? = null,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Next,
    onKeyboardAction: KeyboardActionHandler? = null,
    onAmountChange: (AmountInput) -> Unit,
) {
    BasicAmountField(
        modifier = modifier.fillMaxWidth(),
        label = flow?.label() ?: label,
        amount = amount,
        currencyCode = currencyCode,
        textStyle = VelorTheme.typography.amountLarge.copy(
            color = flow?.color() ?: VelorTheme.colors.ink,
            textAlign = TextAlign.Center,
        ),
        leadingSign = flow?.sign().orEmpty(),
        signed = flow == null,
        enabled = enabled,
        imeAction = imeAction,
        onKeyboardAction = onKeyboardAction,
        onAmountChange = onAmountChange,
    ) { innerTextField, _ ->
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { innerTextField() }
    }
}

private fun FlowType.sign(): String = when (this) {
    FlowType.Expense -> SHOWN_MINUS.toString()
    FlowType.Income -> PLUS_SIGN
    FlowType.Transfer -> ""
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm)) {
            AmountTextField(label = "Valor", amount = AmountInput(), flow = FlowType.Expense, onAmountChange = {})
            FlowType.entries.forEach {
                AmountTextField(
                    label = "Valor",
                    amount = AmountInput(magnitudeCents = 123450),
                    flow = it,
                    onAmountChange = {},
                )
            }
            CompositionLocalProvider(LocalPrivacy provides true) {
                AmountTextField(
                    label = "Valor",
                    amount = AmountInput(magnitudeCents = 123450, prefilled = true),
                    flow = FlowType.Expense,
                    onAmountChange = {},
                )
            }
        }
    }
}
