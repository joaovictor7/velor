package app.velor.core.designsystem.component.amount

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import app.velor.core.designsystem.component.textfield.rememberKeyboardAction
import app.velor.core.designsystem.component.textfield.rememberSyncedTextFieldState
import app.velor.core.designsystem.composition.LocalPrivacy
import app.velor.core.designsystem.extension.trackTextEditing
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.field_value_description
import app.velor.core.designsystem.resources.money_hidden
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.HIDDEN_AMOUNT
import app.velor.core.designsystem.util.currencyPrefix
import app.velor.core.designsystem.util.formatMagnitude
import app.velor.core.domain.finance.model.AmountInput
import org.jetbrains.compose.resources.stringResource

/**
 * The money input shared by the amount components: the system keyboard, digits filling the cents from the right. A
 * [AmountInput.prefilled] value is shown but is not text, so the first digit replaces it, and it is masked while
 * values are hidden. [leadingSign] is drawn before the symbol; [showCurrency] false drops the symbol. The sign of
 * [amount] only counts when [signed].
 */
@Composable
internal fun BasicAmountField(
    modifier: Modifier = Modifier,
    label: String,
    amount: AmountInput,
    currencyCode: String,
    textStyle: TextStyle,
    leadingSign: String = "",
    showCurrency: Boolean = true,
    signed: Boolean = false,
    enabled: Boolean = true,
    imeAction: ImeAction = ImeAction.Done,
    onAmountChange: (AmountInput) -> Unit,
    decorator: TextFieldDecorator,
) {
    val value = if (signed) amount else amount.copy(negative = false)
    val current by rememberUpdatedState(value)
    val state = rememberSyncedTextFieldState(value.typedText) { onAmountChange(current.typed(it)) }
    val masked = LocalPrivacy.current && value.prefilled
    val prefix = leadingSign + if (showCurrency) currencyPrefix(currencyCode) else ""
    val minus = if (value.negative) SHOWN_MINUS.toString() else ""
    val hidden = stringResource(Res.string.money_hidden)
    val spoken = if (masked) stringResource(Res.string.field_value_description, label, hidden) else label
    BasicTextField(
        state = state,
        modifier = modifier.trackTextEditing().semantics { contentDescription = spoken },
        enabled = enabled,
        inputTransformation = AmountInputTransformation(signed),
        textStyle = textStyle,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction),
        onKeyboardAction = rememberKeyboardAction(null, imeAction),
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(VelorTheme.colors.accent),
        outputTransformation = AmountOutputTransformation(
            prefix = prefix,
            emptyText = if (masked) HIDDEN_AMOUNT else minus + prefix + formatMagnitude(value.magnitudeCents),
        ),
        decorator = decorator,
    )
}
