package app.velor.core.designsystem.component.sheet

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.isTraversalGroup
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.button.Button
import app.velor.core.designsystem.component.button.enums.ButtonSize
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.composition.LocalReduceMotion
import app.velor.core.designsystem.theme.VelorTheme

/**
 * The [SideSheet] without a window of its own: it takes its place in the layout, does not dim or block what is beside
 * it and does not take the focus. Used through [AdaptiveSheet] with `docked`.
 */
@Composable
fun SidePanel(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    onDismiss: () -> Unit,
    actions: (@Composable RowScope.() -> Unit)? = null,
    dismissEnabled: Boolean = true,
    scrollable: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    val visibleState = remember { MutableTransitionState(false).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = visibleState,
        enter = if (LocalReduceMotion.current) EnterTransition.None else sideSheetEnter(),
    ) {
        SideSheetContent(
            modifier = modifier
                .width(VelorTheme.sizing.sidePanelWidth)
                .fillMaxHeight()
                .semantics {
                    paneTitle = title
                    isTraversalGroup = true
                },
            title = title,
            subtitle = subtitle,
            leading = leading,
            onClose = { if (dismissEnabled) onDismiss() },
            actions = actions,
            scrollable = scrollable,
            docked = true,
            content = content,
        )
    }
}

@Composable
@PreviewLightDark
@Preview(name = "Tablet", widthDp = 1024, heightDp = 768)
private fun Preview() {
    VelorTheme {
        Box(
            modifier = Modifier.fillMaxSize().background(VelorTheme.colors.bg),
            contentAlignment = Alignment.CenterEnd,
        ) {
            SidePanel(
                title = "Streaming",
                subtitle = "Assinaturas",
                onDismiss = { },
                actions = {
                    Button(modifier = Modifier.weight(1f), text = "Marcar como pago", size = ButtonSize.Large) { }
                },
            ) {
                Text(text = "Conteúdo do painel", variant = TextVariant.BodySmall)
            }
        }
    }
}
