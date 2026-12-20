package app.velor.core.designsystem.component.scaffold

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import app.velor.core.designsystem.theme.VelorTheme

/**
 * True while the window is short (landscape) and the keyboard is open: the screen should then move its header into
 * the scrolling body, so the focused field is not left under a fixed header.
 */
@Composable
fun rememberHeaderInScroll(): Boolean {
    val density = LocalDensity.current
    val limit = with(density) { VelorTheme.sizing.maxHeightList.toPx() }
    return LocalWindowInfo.current.containerSize.height < limit && WindowInsets.ime.getBottom(density) > 0
}
