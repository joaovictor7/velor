package app.velor.core.designsystem.component.scaffold

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.sheet.AdaptiveSheet
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowSizeProvider

/**
 * A list with the [detail] of the chosen item. [detail] receives whether it fits beside the list, to pass on as the
 * `docked` of an [AdaptiveSheet]: when it does, the list gives it room; when it does not, it opens over the list.
 */
@Composable
fun ListDetailLayout(
    modifier: Modifier = Modifier,
    detail: (@Composable (docked: Boolean) -> Unit)?,
    content: @Composable () -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val docked = maxWidth >= VelorTheme.sizing.listDetailMinWidth
        Row(modifier = Modifier.fillMaxSize()) {
            Box(modifier = Modifier.weight(1f).fillMaxHeight()) { content() }
            if (docked) detail?.invoke(true)
        }
        if (!docked) detail?.invoke(false)
    }
}

@Composable
@PreviewLightDark
@Preview(name = "Tablet", widthDp = 1024, heightDp = 768)
private fun Preview() {
    VelorTheme {
        WindowSizeProvider {
            ListDetailLayout(
                modifier = Modifier.background(VelorTheme.colors.bg),
                detail = { docked ->
                    AdaptiveSheet(title = "Streaming", subtitle = "Assinaturas", onDismiss = { }, docked = docked) {
                        Text(text = "Detalhe")
                    }
                },
            ) {
                ContentContainer { Text(text = "Lista") }
            }
        }
    }
}
