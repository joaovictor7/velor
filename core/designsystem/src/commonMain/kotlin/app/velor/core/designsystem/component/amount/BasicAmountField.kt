package app.velor.core.designsystem.component.amount

import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.insert
import androidx.compose.foundation.text.input.placeCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import app.velor.core.designsystem.component.textfield.bringIntoViewWithKeyboard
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
 * values are hidden, showing only a sign the person chose. A typed zero is a "0" in the text, so the cursor stays
 * after it. [leadingSign] is drawn before the symbol; [showCurrency] false drops the symbol. The sign of [amount] only
 * counts when [signed]; the sign button edits the text like the "-" of a keyboard does.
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
    onKeyboardAction: KeyboardActionHandler? = null,
    onAmountChange: (AmountInput) -> Unit,
    decoration: @Composable (innerTextField: @Composable () -> Unit, toggleSign: () -> Unit) -> Unit,
) {
    val value = if (signed) amount else amount.copy(negative = false)
    val current by rememberUpdatedState(value)
    val zero = if (value.prefilled || value.magnitudeCents != 0L) "" else ZERO_DIGIT
    val state = rememberSyncedTextFieldState(value.typedText + zero) { onAmountChange(current.typed(it)) }
    KeepCursorAfterZero(state)
    val masked = LocalPrivacy.current && value.prefilled
    val prefix by rememberUpdatedState(leadingSign + if (showCurrency) currencyPrefix(currencyCode) else "")
    val minus = if (value.negative) SHOWN_MINUS.toString() else ""
    val emptyText by rememberUpdatedState(
        when {
            !masked -> minus + prefix + formatMagnitude(value.magnitudeCents)
            value.signChosen -> minus.ifEmpty { PLUS_SIGN } + HIDDEN_AMOUNT
            else -> HIDDEN_AMOUNT
        },
    )
    val inputTransformation = remember(signed) {
        AmountInputTransformation(signed = signed, keepZero = { !current.prefilled })
    }
    val outputTransformation = remember { AmountOutputTransformation({ prefix }, { emptyText }) }
    val hidden = stringResource(Res.string.money_hidden)
    val spoken = if (masked) stringResource(Res.string.field_value_description, label, hidden) else label
    BasicTextField(
        state = state,
        modifier = modifier
            .trackTextEditing()
            .semantics { contentDescription = spoken }
            .bringIntoViewWithKeyboard(),
        enabled = enabled,
        inputTransformation = inputTransformation,
        textStyle = textStyle,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = imeAction),
        onKeyboardAction = rememberKeyboardAction(onKeyboardAction, imeAction),
        lineLimits = TextFieldLineLimits.SingleLine,
        cursorBrush = SolidColor(VelorTheme.colors.accent),
        outputTransformation = outputTransformation,
        decorator = { innerTextField -> decoration(innerTextField) { state.toggleSign() } },
    )
}

/** A digit typed before the zero would multiply the amount by ten. */
@Composable
private fun KeepCursorAfterZero(state: TextFieldState) {
    LaunchedEffect(state) {
        snapshotFlow {
            state.text.trimStart(TYPED_MINUS).toString() == ZERO_DIGIT &&
                state.selection.collapsed &&
                state.selection.end < state.text.length
        }.collect { beforeZero ->
            if (beforeZero) state.edit { placeCursorAtEnd() }
        }
    }
}

private fun TextFieldState.toggleSign() = edit {
    if (length > 0 && charAt(0) == TYPED_MINUS) replace(0, 1, "") else insert(0, TYPED_MINUS.toString())
    placeCursorAtEnd()
}
