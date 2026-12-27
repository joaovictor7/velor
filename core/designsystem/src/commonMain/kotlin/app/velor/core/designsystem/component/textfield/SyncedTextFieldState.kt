package app.velor.core.designsystem.component.textfield

import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop

/**
 * A [TextFieldState] that follows [value] when the owner replaces the text and reports what the user types through
 * [onValueChange]; a value that only echoes the last typed text never overwrites newer typing.
 * On the first composition [value] wins over any text the system restored.
 */
@Composable
fun rememberSyncedTextFieldState(value: String, onValueChange: (String) -> Unit): TextFieldState =
    rememberSynced(value, { it }, {}, onValueChange)

/**
 * A field whose text is shown and reported in another case while the [state] keeps what was typed. A value set by the
 * owner stays as it is until the user changes it.
 */
class CasedTextFieldState internal constructor(
    val state: TextFieldState,
    val outputTransformation: OutputTransformation,
    private val reportedAs: (String) -> String,
) {
    val text: String get() = reportedAs(state.text.toString())
}

/** [rememberSyncedTextFieldState] for a field that starts with a capital letter. */
@Composable
fun rememberCapitalizedTextFieldState(value: String, onValueChange: (String) -> Unit): CasedTextFieldState =
    rememberCased(value, { it.capitalizeFirst() }, onValueChange)

/** [rememberSyncedTextFieldState] for a field all in upper case. */
@Composable
fun rememberUpperCaseTextFieldState(value: String, onValueChange: (String) -> Unit): CasedTextFieldState =
    rememberCased(value, { it.upperCaseSameLength() }, onValueChange)

@Composable
private fun rememberCased(
    value: String,
    casing: (String) -> String,
    onValueChange: (String) -> Unit,
): CasedTextFieldState {
    val kept = remember { mutableStateOf(value) }
    val reportedAs: (String) -> String = remember { { if (it == kept.value) it else casing(it) } }
    val state = rememberSynced(value, reportedAs, { kept.value = it }, onValueChange)
    val outputTransformation = remember { CasingOutput(casing) { kept.value } }
    return remember(state) { CasedTextFieldState(state, outputTransformation, reportedAs) }
}

@Composable
private fun rememberSynced(
    value: String,
    reportedAs: (String) -> String,
    onOwnerText: (String) -> Unit,
    onValueChange: (String) -> Unit,
): TextFieldState {
    val state = rememberTextFieldState(value)
    val latest by rememberUpdatedState(onValueChange)
    val reported = remember { LastText(null) }
    LaunchedEffect(value) {
        if (reportedAs(state.text.toString()) != value && value != reported.text) {
            reported.text = value
            onOwnerText(value)
            state.setTextAndPlaceCursorAtEnd(value)
        }
        if (reported.text == null) reported.text = value
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.drop(1).collect {
            val text = reportedAs(it)
            if (text != reported.text) {
                reported.text = text
                latest(text)
            }
        }
    }
    return state
}

private class LastText(var text: String?)
