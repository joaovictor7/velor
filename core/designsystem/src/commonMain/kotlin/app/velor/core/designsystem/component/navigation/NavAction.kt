package app.velor.core.designsystem.component.navigation

import androidx.compose.runtime.Immutable
import app.velor.core.designsystem.component.flow.enums.FlowType

/** The main action of the navigation: the button opens a menu to choose one of [options]. */
@Immutable
class NavAction(
    val label: String,
    val shortcut: String? = null,
    val options: List<NavActionOption>,
)

@Immutable
class NavActionOption(
    val flow: FlowType,
    val onClick: () -> Unit,
)
