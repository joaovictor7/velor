package app.velor.core.designsystem.component.textfield

import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction

@Composable
internal fun rememberKeyboardAction(handler: KeyboardActionHandler?, imeAction: ImeAction): KeyboardActionHandler? {
    val controller = LocalSoftwareKeyboardController.current
    val current = rememberUpdatedState(handler)
    val closesKeyboard = imeAction == ImeAction.Done || imeAction == ImeAction.Search
    return remember(controller, closesKeyboard) {
        if (!closesKeyboard) {
            null
        } else {
            KeyboardActionHandler { performDefaultAction ->
                current.value?.onKeyboardAction(performDefaultAction)
                controller?.hide()
            }
        }
    } ?: handler
}
