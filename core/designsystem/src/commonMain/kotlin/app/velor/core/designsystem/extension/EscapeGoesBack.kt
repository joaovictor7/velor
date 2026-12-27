package app.velor.core.designsystem.extension

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.navigationevent.DirectNavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.window.WindowWidthClass

/**
 * On windows of the [from] class or wider, turns an Esc that nothing inside this node handled into a back event, so
 * it still works while a text field has the focus. The focus is cleared first.
 */
@Composable
fun Modifier.escapeGoesBack(from: WindowWidthClass = WindowWidthClass.Expanded): Modifier {
    val dispatcher = LocalNavigationEventDispatcherOwner.current?.navigationEventDispatcher
    if (dispatcher == null || LocalWindowWidthClass.current < from) return this
    val input = remember { DirectNavigationEventInput() }
    val focusManager = LocalFocusManager.current
    DisposableEffect(dispatcher) {
        dispatcher.addInput(input)
        onDispose { dispatcher.removeInput(input) }
    }
    // The web text input hands keys only to the focused nodes, never to the Esc-to-back handling of the canvas.
    return onKeyEvent { event ->
        val escape = event.type == KeyEventType.KeyDown && event.key == Key.Escape
        if (escape) {
            // A field left focused behind a dialog would take the next Esc, which would never reach the dialog.
            focusManager.clearFocus()
            input.backCompleted()
        }
        escape
    }
}
