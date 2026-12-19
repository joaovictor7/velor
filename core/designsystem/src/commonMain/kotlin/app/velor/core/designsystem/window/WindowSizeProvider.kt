package app.velor.core.designsystem.window

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import app.velor.core.designsystem.composition.LocalWindowWidthClass

/** Measures the available width and exposes its [WindowWidthClass] through [LocalWindowWidthClass]. */
@Composable
fun WindowSizeProvider(
    modifier: Modifier = Modifier.fillMaxSize(),
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = modifier) {
        CompositionLocalProvider(LocalWindowWidthClass provides WindowWidthClass.fromWidth(maxWidth)) {
            content()
        }
    }
}
