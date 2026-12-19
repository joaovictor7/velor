package app.velor.core.designsystem.component.textfield

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.drop

/**
 * A [TextFieldState] that follows [value] when the owner replaces the text and reports what the user types through
 * [onValueChange]; a value that only echoes the last typed text never overwrites newer typing.
 */
@Composable
fun rememberSyncedTextFieldState(value: String, onValueChange: (String) -> Unit): TextFieldState {
    val state = rememberTextFieldState(value)
    val latest by rememberUpdatedState(onValueChange)
    val reported = remember { LastText(value) }
    LaunchedEffect(value) {
        if (value != reported.text && state.text.toString() != value) {
            reported.text = value
            state.setTextAndPlaceCursorAtEnd(value)
        }
    }
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.drop(1).collect {
            reported.text = it
            latest(it)
        }
    }
    return state
}

private class LastText(var text: String)
