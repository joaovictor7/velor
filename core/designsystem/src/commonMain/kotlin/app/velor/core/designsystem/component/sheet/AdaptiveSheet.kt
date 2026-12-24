package app.velor.core.designsystem.component.sheet

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.velor.core.designsystem.composition.LocalToastState
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.window.WindowWidthClass

/**
 * Shows a [BottomSheet] on Compact windows and a [SideSheet] on Medium and Expanded ones. With [dismissEnabled] false
 * the gesture, the scrim, Esc and Back do not close it. [leading] and [subtitle] make the title of an item, such as an
 * entry with its category. The app's toast shows over the bottom of the content.
 */
@Composable
fun AdaptiveSheet(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    onDismiss: () -> Unit,
    actions: (@Composable RowScope.() -> Unit)? = null,
    dismissEnabled: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (LocalWindowWidthClass.current == WindowWidthClass.Compact) {
        BottomSheet(
            modifier = modifier,
            onDismiss = onDismiss,
            title = title,
            subtitle = subtitle,
            leading = leading,
            actions = actions,
            dismissEnabled = dismissEnabled,
            toastState = LocalToastState.current,
            content = content,
        )
    } else {
        SideSheet(
            modifier = modifier,
            title = title,
            subtitle = subtitle,
            leading = leading,
            onDismiss = onDismiss,
            actions = actions,
            dismissEnabled = dismissEnabled,
            toastState = LocalToastState.current,
            content = content,
        )
    }
}
