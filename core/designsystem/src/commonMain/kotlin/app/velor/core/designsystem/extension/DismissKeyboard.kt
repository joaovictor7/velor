package app.velor.core.designsystem.extension

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalViewConfiguration

internal class TouchDismissTracker(private val touchSlop: Float) {
    private var start = Offset.Zero
    private var blocked = false
    private var scrolled = false

    fun begin(position: Offset, consumed: Boolean) {
        start = position
        blocked = consumed
        scrolled = false
    }

    fun move(position: Offset, consumed: Boolean, pressedPointers: Int) {
        if (consumed || pressedPointers > 1 || (position - start).getDistance() > touchSlop) blocked = true
    }

    fun scrolledByUser() {
        scrolled = true
    }

    fun shouldDismiss(): Boolean = scrolled || !blocked
}

/** Reads the on-screen keyboard state on demand, so the caller is not recomposed while the keyboard animates. */
@Composable
fun rememberKeyboardOpen(): () -> Boolean {
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    return remember(ime, density) { { ime.getBottom(density) > 0 } }
}

/**
 * Drops the focus, and so closes the on-screen keyboard, when a touch ends on this content without any child
 * consuming it or dragging, and when the user scrolls it vertically; the scroll closes it only after the finger
 * lifts, so the layout does not change under the drag. It never consumes events and adds no semantics.
 * It does nothing while [keyboardOpen] is false; pass the state captured outside popups and dialogs, which may
 * not receive the window insets. Windows and popups of their own need the modifier inside them.
 */
@Composable
fun Modifier.dismissKeyboardOnOutsideTouch(keyboardOpen: () -> Boolean = rememberKeyboardOpen()): Modifier {
    val focusManager = rememberUpdatedState(LocalFocusManager.current)
    return dismissOnOutsideTouch(isOpen = keyboardOpen, onDismiss = { focusManager.value.clearFocus() })
}

/**
 * The rule of [dismissKeyboardOnOutsideTouch] for anything else that closes: calls [onDismiss] while [isOpen], on a
 * touch that no child consumed or dragged, and on a vertical scroll by the user while [scrollDismisses].
 */
@Composable
fun Modifier.dismissOnOutsideTouch(
    isOpen: () -> Boolean,
    onDismiss: () -> Unit,
    scrollDismisses: () -> Boolean = { true },
): Modifier {
    val currentIsOpen = rememberUpdatedState(isOpen)
    val currentOnDismiss = rememberUpdatedState(onDismiss)
    val currentScrollDismisses = rememberUpdatedState(scrollDismisses)
    val touchSlop = LocalViewConfiguration.current.touchSlop
    val tracker = remember(touchSlop) { TouchDismissTracker(touchSlop) }
    val connection = remember(tracker) {
        VerticalUserScrollConnection(tracker) { currentIsOpen.value() && currentScrollDismisses.value() }
    }
    return this
        .nestedScroll(connection)
        .pointerInput(tracker) {
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Final)
                tracker.begin(down.position, down.isConsumed)
                do {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                    val tracked = event.changes.firstOrNull { it.id == down.id } ?: event.changes.first()
                    tracker.move(
                        position = tracked.position,
                        consumed = event.changes.any { it.isConsumed },
                        pressedPointers = event.changes.count { it.pressed },
                    )
                } while (event.changes.any { it.pressed })
                if (tracker.shouldDismiss() && currentIsOpen.value()) currentOnDismiss.value()
            }
        }
}

/**
 * While [enabled], a touch on this content, gaps included, does not count as outside for [dismissOnOutsideTouch] and
 * [dismissKeyboardOnOutsideTouch]. Children and scrolling still get the touch, and no semantics are added.
 */
fun Modifier.keepOpenOnTouch(enabled: Boolean = true): Modifier = if (!enabled) {
    this
} else {
    pointerInput(Unit) { awaitEachGesture { awaitFirstDown(requireUnconsumed = false).consume() } }
}

private class VerticalUserScrollConnection(
    private val tracker: TouchDismissTracker,
    private val watching: () -> Boolean,
) : NestedScrollConnection {
    override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
        if (source == NestedScrollSource.UserInput && available.y != 0f && watching()) {
            tracker.scrolledByUser()
        }
        return Offset.Zero
    }
}
