package app.velor.core.designsystem.component.toast

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import app.velor.core.designsystem.composition.LocalToastState

/** Provides the [ToastState] of [center] to every scaffold below, which shows it by default. */
@Composable
fun ToastProvider(center: ToastCenter, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalToastState provides center.state, content = content)
}
