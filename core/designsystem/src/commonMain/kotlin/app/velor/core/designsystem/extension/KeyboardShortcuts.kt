package app.velor.core.designsystem.extension

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.focusTarget
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import app.velor.core.designsystem.composition.LocalTextEditingTracker

@Stable
class TextEditingTracker {
    private var focusedFields by mutableIntStateOf(0)

    val isEditing: Boolean get() = focusedFields > 0

    internal fun gained() {
        focusedFields++
    }

    internal fun lost() {
        if (focusedFields > 0) focusedFields--
    }
}

@Composable
internal fun Modifier.trackTextEditing(): Modifier {
    val tracker = LocalTextEditingTracker.current
    var focused by remember { mutableStateOf(false) }
    DisposableEffect(tracker) {
        onDispose { if (focused) tracker.lost() }
    }
    return onFocusChanged {
        if (it.hasFocus != focused) {
            focused = it.hasFocus
            if (focused) tracker.gained() else tracker.lost()
        }
    }
}

/**
 * Runs the action mapped to a pressed [Key]. Plain keys fire only without Ctrl, Meta or Alt, and are ignored
 * while a design system text field has focus (Escape still fires); with [requireCommand], Ctrl or Meta must be held.
 * Attach it to an ancestor of the focusable content, since key events travel from the focused node upward.
 */
@Composable
fun Modifier.keyboardShortcuts(
    shortcuts: Map<Key, () -> Unit>,
    requireCommand: Boolean = false,
    enabled: Boolean = true,
): Modifier {
    val tracker = LocalTextEditingTracker.current
    val current = rememberUpdatedState(shortcuts)
    return onPreviewKeyEvent { event ->
        val command = event.isCtrlPressed || event.isMetaPressed
        val skip = !enabled ||
            event.type != KeyEventType.KeyDown ||
            event.isAltPressed ||
            command != requireCommand ||
            (tracker.isEditing && !command && event.key != Key.Escape)
        val action = if (skip) null else current.value[event.key]
        action?.invoke()
        action != null
    }
}

/**
 * Takes the focus whenever nothing inside this node has it and no design system text field is being edited, so
 * [keyboardShortcuts] keeps receiving keys. Attach it after [keyboardShortcuts]; with [enabled] false it takes nothing.
 */
@Composable
fun Modifier.holdShortcutsFocus(enabled: Boolean = true): Modifier {
    val tracker = LocalTextEditingTracker.current
    val requester = remember { FocusRequester() }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(tracker, enabled) {
        if (enabled) snapshotFlow { focused || tracker.isEditing }.collect { if (!it) requester.requestFocus() }
    }
    return focusRequester(requester).onFocusChanged { focused = it.hasFocus }.focusTarget()
}
