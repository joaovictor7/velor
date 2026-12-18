package app.velor.core.designsystem.component.toast

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.theme.VelorTheme
import kotlinx.coroutines.delay

@Composable
fun ToastHost(
    modifier: Modifier = Modifier,
    state: ToastState,
) {
    val data = state.current
    LaunchedEffect(data?.id) {
        if (data != null) {
            delay(data.duration)
            state.dismiss()
        }
    }
    AnimatedContent(
        modifier = modifier,
        targetState = data,
        contentKey = { it?.id },
        transitionSpec = {
            (fadeIn() + slideInVertically { it / 2 }) togetherWith (fadeOut() + slideOutVertically { it / 2 })
        },
        contentAlignment = Alignment.BottomCenter,
    ) { toast ->
        if (toast != null) {
            Toast(
                message = toast.message,
                kind = toast.kind,
                actionLabel = toast.actionLabel,
                onAction = toast.onAction?.let { action ->
                    {
                        action()
                        state.dismiss()
                    }
                },
            )
        } else {
            Box {}
        }
    }
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        val state = rememberToastState()
        LaunchedEffect(Unit) { state.show(message = "Salvo", actionLabel = "Desfazer", onAction = { }) }
        ToastHost(state = state)
    }
}
