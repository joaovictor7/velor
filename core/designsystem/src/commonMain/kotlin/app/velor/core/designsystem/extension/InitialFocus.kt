package app.velor.core.designsystem.extension

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.window.WindowWidthClass

/**
 * Focuses the first field inside the node holding the returned requester, once per screen, as soon as [ready], and
 * only on Expanded windows. Resizing, rotating or coming back does not focus it again.
 */
@Composable
fun rememberExpandedWindowInitialFocus(ready: Boolean = true): FocusRequester {
    val requester = remember { FocusRequester() }
    val expanded = LocalWindowWidthClass.current == WindowWidthClass.Expanded
    var decided by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(ready) {
        if (ready && !decided) {
            decided = true
            if (expanded) requester.requestFocus()
        }
    }
    return requester
}
