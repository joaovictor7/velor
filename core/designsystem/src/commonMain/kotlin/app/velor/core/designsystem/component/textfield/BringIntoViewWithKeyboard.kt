package app.velor.core.designsystem.component.textfield

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntSize
import app.velor.core.designsystem.theme.VelorTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter

private const val KEYBOARD_SETTLE_MS = 250L

/** Scrolls the whole field into view, frame included, when it is focused and the on-screen keyboard is open. */
@Composable
internal fun Modifier.bringIntoViewWithKeyboard(): Modifier {
    val bringIntoView = remember { BringIntoViewRequester() }
    var focused by remember { mutableStateOf(false) }
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    var fieldSize by remember { mutableStateOf(IntSize.Zero) }
    val visibleMargin = with(density) { VelorTheme.spacing.sm.toPx() }
    LaunchedEffect(focused) {
        if (focused) {
            snapshotFlow { ime.getBottom(density) > 0 }.distinctUntilChanged().filter { it }.collect {
                delay(KEYBOARD_SETTLE_MS)
                val width = fieldSize.width.toFloat()
                bringIntoView.bringIntoView(Rect(0f, -visibleMargin, width, fieldSize.height + visibleMargin))
            }
        }
    }
    return bringIntoViewRequester(bringIntoView)
        .onSizeChanged { fieldSize = it }
        .onFocusChanged { focused = it.isFocused }
}
