package app.velor.core.designsystem.component.amount

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.flow.color
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.DEFAULT_CURRENCY_CODE
import app.velor.core.domain.finance.model.AmountInput

private const val LABEL_MAX_LINES = 2

/**
 * A second amount of a form, such as what arrived in the destination account of a transfer between currencies: the
 * ready [label] on the left and the amount large on the right, in muted colour while it is zero. It is typed with
 * the system keyboard and takes the transfer colour while focused. A [AmountInput.prefilled] value is masked while
 * values are hidden, also for screen readers.
 */
@Composable
fun AmountField(
    modifier: Modifier = Modifier,
    label: String,
    amount: AmountInput,
    currencyCode: String = DEFAULT_CURRENCY_CODE,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Done,
    onAmountChange: (AmountInput) -> Unit,
) {
    val colors = VelorTheme.colors
    val shape = RoundedCornerShape(VelorTheme.radius.large)
    val masked = LocalPrivacy.current && amount.prefilled
    var focused by remember { mutableStateOf(false) }
    BasicAmountField(
        modifier = modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused },
        label = label,
        amount = amount,
        currencyCode = currencyCode,
        textStyle = VelorTheme.typography.amountMedium.copy(
            color = if (amount.magnitudeCents == 0L && !masked) colors.muted else colors.ink,
            textAlign = TextAlign.End,
        ),
        enabled = enabled,
        imeAction = imeAction,
        onAmountChange = onAmountChange,
    ) { innerTextField, _ ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = VelorTheme.sizing.controlLg)
                .background(colors.surface, shape)
                .border(VelorTheme.stroke.regular, if (focused) FlowType.Transfer.color() else colors.line, shape)
                .padding(horizontal = VelorTheme.spacing.md, vertical = VelorTheme.spacing.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.sm),
        ) {
            Text(
                modifier = Modifier.weight(1f).clearAndSetSemantics { },
                text = label,
                variant = TextVariant.BodySmall,
                color = colors.muted,
                maxLines = LABEL_MAX_LINES,
                overflow = TextOverflow.Ellipsis,
            )
            innerTextField()
        }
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
                onAmountChange = {},
            )
            AmountField(label = "Entrou em Inter", amount = AmountInput(), onAmountChange = {})
            AmountField(
                label = "Entrou em Revolut",
                amount = AmountInput(magnitudeCents = 123456789),
                currencyCode = "CHF",
                onAmountChange = {},
            )
            CompositionLocalProvider(LocalPrivacy provides true) {
                AmountField(
                    label = "Entrou em Wise",
                    amount = AmountInput(magnitudeCents = 10000, prefilled = true),
                    currencyCode = "USD",
                    onAmountChange = {},
                )
            }
        }
    }
}
