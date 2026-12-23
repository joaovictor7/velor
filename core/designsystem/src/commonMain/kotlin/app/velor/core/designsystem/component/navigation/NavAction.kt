package app.velor.core.designsystem.component.navigation

import androidx.compose.runtime.Immutable
import app.velor.core.designsystem.component.flow.enums.FlowType

/**
 * The main action of the navigation. With [options] the button opens a menu to choose one of them, and [onClick] is
 * only for who goes straight to the action, like the keyboard [shortcut]; without them the button calls [onClick].
 */
@Immutable
class NavAction(
    val label: String,
    val shortcut: String? = null,
    val options: List<NavActionOption> = emptyList(),
    val onClick: () -> Unit,
)

@Immutable
class NavActionOption(
    val flow: FlowType,
    val onClick: () -> Unit,
)
