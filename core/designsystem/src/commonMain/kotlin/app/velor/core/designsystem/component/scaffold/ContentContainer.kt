package app.velor.core.designsystem.component.scaffold

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.window.WindowSizeProvider
import app.velor.core.designsystem.window.contentPadding

private val headerTopSpace = VelorTheme.spacing.sm
private val headerBottomSpace = VelorTheme.spacing.md

/**
 * Applies the horizontal padding of the current window width class and centers content capped at [maxWidth]. A
 * [header] goes first, with the space above and below it ([HeaderSlot]); the header itself has no external space.
 */
@Composable
fun ContentContainer(
    modifier: Modifier = Modifier,
    maxWidth: Dp = Dp.Unspecified,
    header: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val padding = LocalWindowWidthClass.current.contentPadding
    Box(
        modifier = modifier.fillMaxWidth().padding(horizontal = padding),
        contentAlignment = Alignment.TopCenter,
    ) {
        Column(
            modifier = (if (maxWidth == Dp.Unspecified) Modifier else Modifier.widthIn(max = maxWidth)).fillMaxWidth(),
        ) {
            if (header != null) HeaderSlot(header)
            content()
        }
    }
}

/** The one place that owns the space around a screen header: above it and between it and the content. */
@Composable
fun HeaderSlot(header: @Composable () -> Unit) {
    Spacer(modifier = Modifier.height(headerTopSpace))
    header()
    Spacer(modifier = Modifier.height(headerBottomSpace))
}

@Composable
@PreviewLightDark
@Preview(name = "Desktop", widthDp = 1280, heightDp = 400)
private fun Preview() {
    VelorTheme {
        WindowSizeProvider {
            ContentContainer(maxWidth = 960.dp) {
                Text(text = "Conteúdo")
            }
        }
    }
}
