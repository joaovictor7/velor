package app.velor.core.designsystem.extension

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.currentStateAsState
import app.velor.core.designsystem.composition.LocalTextEditingTracker

/** Whether ← and → change the item on screen. Only on the web: on Android these keys move the focus. */
internal expect val sideArrowsChangeItem: Boolean

/** Takes ← and → from a shell to the screen it shows. The shell provides it in [LocalSideArrowShortcuts]. */
@Stable
class SideArrowShortcuts {
    private var current: SideArrowKeys? = null

    internal fun attach(keys: SideArrowKeys) {
        current = keys
    }

    internal fun detach(keys: SideArrowKeys) {
        if (current === keys) current = null
    }

    internal fun onKeyEvent(event: KeyEvent): Boolean = current?.onKeyEvent(event) ?: false
}

/** The shell around the screens, or null for a screen that is not inside one. */
val LocalSideArrowShortcuts = staticCompositionLocalOf<SideArrowShortcuts?> { null }

/**
 * Hands ← and → to the screen that uses [Modifier.sideArrowShortcuts], after every focused component inside this node
 * had its chance. Attach it before [holdShortcutsFocus], which keeps the keys coming.
 */
fun Modifier.dispatchSideArrows(shortcuts: SideArrowShortcuts): Modifier = onKeyEvent(shortcuts::onKeyEvent)

/**
 * On the web, ← runs [onPrevious] and → runs [onNext], once for each press, while this screen is the one on display.
 * They stay quiet with [enabled] false, with a modifier key and while a design system text field is edited;
 * [nextEnabled] is false at the last item.
 *
 * Inside a shell the keys come from its [LocalSideArrowShortcuts] and the focus stays as it is. Outside one, this node
 * holds the focus when nothing inside it does, so attach it to the root of the screen.
 */
@Composable
fun Modifier.sideArrowShortcuts(
    enabled: Boolean = true,
    nextEnabled: Boolean = true,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
): Modifier {
    if (!sideArrowsChangeItem) return this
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
    val shell = LocalSideArrowShortcuts.current
    LifecycleResumeEffect(shell, keys) {
        shell?.attach(keys)
        onPauseOrDispose {
            shell?.detach(keys)
            keys.reset()
        }
    }
    if (shell != null) return this
    val resumed = LocalLifecycleOwner.current.lifecycle.currentStateAsState().value == Lifecycle.State.RESUMED
    return onKeyEvent { resumed && keys.onKeyEvent(it) }.holdShortcutsFocus(enabled = enabled && resumed)
}

@Stable
internal class SideArrowKeys(
    private val enabled: () -> Boolean,
    private val onPrevious: () -> Unit,
    private val onNext: () -> Unit,
) {
    private var held: Key? = null

    /** The key up of a key held while the window or the screen changes never comes. */
    fun reset() {
        held = null
    }

    fun onKeyEvent(event: KeyEvent): Boolean {
        val key = event.key
        if (key != Key.DirectionLeft && key != Key.DirectionRight) return false
        if (event.type != KeyEventType.KeyDown) {
            if (held == key) held = null
            return false
        }
        if (event.isAltPressed || event.isCtrlPressed || event.isMetaPressed || event.isShiftPressed) return false
        val repeated = held == key
        held = key
        if (!enabled()) return false
        when {
            repeated -> Unit
            key == Key.DirectionLeft -> onPrevious()
            else -> onNext()
        }
        return true
    }
}
