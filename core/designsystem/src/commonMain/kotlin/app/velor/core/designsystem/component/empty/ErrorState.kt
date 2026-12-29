package app.velor.core.designsystem.component.empty

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.ui.resources.try_again
import org.jetbrains.compose.resources.stringResource
import app.velor.core.ui.resources.Res as UiRes

@Composable
fun ErrorState(
    modifier: Modifier = Modifier,
    title: String,
    text: String,
    onRetry: () -> Unit,
) {
    EmptyState(
        modifier = modifier,
        title = title,
        text = text,
        action = { Button(text = stringResource(UiRes.string.try_again), onClick = onRetry) },
    )
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        ErrorState(
            title = "Não foi possível abrir o extrato",
            text = "Tente de novo em instantes.",
            onRetry = { },
        )
    }
}
