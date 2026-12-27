package app.velor.core.designsystem.component.sheet

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.velor.core.designsystem.composition.LocalWindowWidthClass
import app.velor.core.designsystem.window.WindowWidthClass

/**
 * Shows a [BottomSheet] on Compact windows and a [SideSheet] on Medium and Expanded ones. With [dismissEnabled] false
 * the gesture, the scrim, Esc and Back do not close it. [leading] and [subtitle] make the title of an item, such as an
 * entry with its category. The app's toast shows over the bottom of the content. The body scrolls as a whole; for a
 * long list, set [scrollable] to false and give the list `Modifier.weight(1f, fill = false)`: it takes the height that
 * is left and scrolls by itself, with what comes before it, such as a search field, always in sight. With [docked],
 * given by `ListDetailLayout`, it is a [SidePanel] in the place where it is called, whatever the window.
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
    scrollable: Boolean = true,
    docked: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    if (docked) {
        SidePanel(
            modifier = modifier,
            title = title,
            subtitle = subtitle,
            leading = leading,
            onDismiss = onDismiss,
            actions = actions,
            dismissEnabled = dismissEnabled,
            scrollable = scrollable,
            content = content,
        )
    } else if (LocalWindowWidthClass.current == WindowWidthClass.Compact) {
        BottomSheet(
            modifier = modifier,
            onDismiss = onDismiss,
            title = title,
            subtitle = subtitle,
            leading = leading,
            actions = actions,
            dismissEnabled = dismissEnabled,
            scrollable = scrollable,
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
            scrollable = scrollable,
            content = content,
        )
    }
}
