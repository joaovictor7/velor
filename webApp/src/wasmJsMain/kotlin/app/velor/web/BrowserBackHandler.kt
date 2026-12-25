@file:OptIn(ExperimentalWasmJsInterop::class)

package app.velor.web

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.navigationevent.NavigationEventDispatcher
import androidx.navigationevent.NavigationEventInput
import androidx.navigationevent.compose.LocalNavigationEventDispatcherOwner
import kotlinx.browser.window
import org.w3c.dom.events.Event

@Composable
internal fun BrowserBackHandler() {
    val dispatcher = checkNotNull(LocalNavigationEventDispatcherOwner.current).navigationEventDispatcher
    DisposableEffect(dispatcher) {
        val input = BrowserBackInput()
        dispatcher.addInput(input)
        onDispose { dispatcher.removeInput(input) }
    }
}

private class BrowserBackInput : NavigationEventInput() {

    private var canGoBack = false
    private var ownMove = false
    private val onPopState: (Event) -> Unit = { popped() }

    override fun onAdded(dispatcher: NavigationEventDispatcher) {
        window.addEventListener("popstate", onPopState)
    }

    override fun onRemoved() {
        window.removeEventListener("popstate", onPopState)
    }

    override fun onHasEnabledHandlersChanged(hasEnabledHandlers: Boolean) {
        canGoBack = hasEnabledHandlers
        if (canGoBack && !ownMove && !onAppEntry()) pushAppEntry()
    }

    private fun popped() {
        when {
            ownMove -> ownMove = false
            // Landing on the app entry means the browser went forward: undo it without touching the screens.
            onAppEntry() -> {
                ownMove = true
                window.history.back()
            }
            canGoBack -> {
                ownMove = true
                dispatchOnBackCompleted()
                // Chrome skips entries pushed from popstate, so go forward to the existing one instead.
                if (canGoBack) window.history.forward() else ownMove = false
            }
            // The entry pushed for a screen already closed inside the app is still there: keep going back.
            else -> window.history.back()
        }
    }
}

private fun onAppEntry(): Boolean = js("window.history.state !== null && window.history.state.velorDepth === 1")

private fun pushAppEntry(): Unit = js("window.history.pushState({ velorDepth: 1 }, '')")
