package app.velor.core.designsystem.component.sheet

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.window.WindowWidthClass

/** Shows a [BottomSheet] on Compact windows and a [SideSheet] on Medium and Expanded ones. */
@Composable
fun AdaptiveSheet(
    modifier: Modifier = Modifier,
    title: String,
    onDismiss: () -> Unit,
    actions: (@Composable RowScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalWindowWidthClass.current == WindowWidthClass.Compact) {
        BottomSheet(modifier = modifier, onDismiss = onDismiss, title = title, actions = actions, content = content)
    } else {
        SideSheet(modifier = modifier, title = title, onDismiss = onDismiss, actions = actions, content = content)
    }
}
