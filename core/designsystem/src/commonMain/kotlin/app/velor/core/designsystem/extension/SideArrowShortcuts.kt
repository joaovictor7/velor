package app.velor.core.designsystem.extension

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.lifecycle.compose.LifecycleResumeEffect
import app.velor.core.designsystem.composition.LocalTextEditingTracker

internal expect val sideArrowsChangeItem: Boolean

internal expect val KeyEvent.isRepeat: Boolean

internal val LocalSideArrowShortcuts = staticCompositionLocalOf<SideArrowShortcuts?> { null }

@Stable
internal class SideArrowShortcuts {
    private var current by mutableStateOf<SideArrowKeys?>(null)
    var everUsed by mutableStateOf(false)
        private set
    val active: Boolean get() = current != null

    fun attach(keys: SideArrowKeys) {
        current = keys
        everUsed = true
    }

    fun detach(keys: SideArrowKeys) {
        if (current === keys) current = null
    }

    fun onKeyEvent(event: KeyEvent): Boolean = current?.onKeyEvent(event) ?: false
}

@Composable
internal fun Modifier.receiveSideArrows(shortcuts: SideArrowShortcuts, holdsFocus: Boolean): Modifier {
    if (!shortcuts.everUsed) return this
    val receiver = onKeyEvent(shortcuts::onKeyEvent)
    return if (holdsFocus) receiver.holdShortcutsFocus(enabled = shortcuts.active) else receiver
}

@Composable
fun SideArrowShortcutsEffect(
    enabled: Boolean = true,
    nextEnabled: Boolean = true,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
) {
    if (!sideArrowsChangeItem) return
    val shortcuts = LocalSideArrowShortcuts.current ?: return
    val tracker = LocalTextEditingTracker.current
    val currentEnabled by rememberUpdatedState(enabled)
    val currentNextEnabled by rememberUpdatedState(nextEnabled)
    val currentOnPrevious by rememberUpdatedState(onPrevious)
    val currentOnNext by rememberUpdatedState(onNext)
    val keys = remember(tracker) {
        SideArrowKeys(
            enabled = { currentEnabled && !tracker.isEditing },
            onPrevious = { currentOnPrevious() },
            onNext = { if (currentNextEnabled) currentOnNext() },
        )
    }
    LifecycleResumeEffect(shortcuts, keys) {
        shortcuts.attach(keys)
        onPauseOrDispose { shortcuts.detach(keys) }
    }
}

@Stable
internal class SideArrowKeys(
    private val enabled: () -> Boolean,
    private val onPrevious: () -> Unit,
    private val onNext: () -> Unit,
) {
    fun onKeyEvent(event: KeyEvent): Boolean {
        val action = when (event.key) {
            Key.DirectionLeft -> onPrevious
            Key.DirectionRight -> onNext
            else -> return false
        }
        val modified = event.isAltPressed || event.isCtrlPressed || event.isMetaPressed || event.isShiftPressed
        if (event.type != KeyEventType.KeyDown || modified || !enabled()) return false
        if (!event.isRepeat) action()
        return true
    }
}
