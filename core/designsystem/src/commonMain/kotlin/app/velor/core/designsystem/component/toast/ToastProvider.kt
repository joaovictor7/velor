package app.velor.core.designsystem.component.toast

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import app.velor.core.designsystem.composition.LocalToastState
import kotlinx.coroutines.launch

/** Shows the requests of [center] in the [ToastState] that every scaffold below uses by default. */
@Composable
fun ToastProvider(center: ToastCenter, content: @Composable () -> Unit) {
    val state = rememberToastState()
    val scope = rememberCoroutineScope()
    LaunchedEffect(center, state) {
        center.requests.collect { request ->
            state.show(
                message = request.message,
                kind = request.kind,
                actionLabel = request.actionLabel,
                onAction = request.onAction?.let { action -> { scope.launch { action() } } },
            )
        }
    }
    CompositionLocalProvider(LocalToastState provides state, content = content)
}
