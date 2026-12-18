package app.velor.core.designsystem.component.navigation

import androidx.compose.runtime.Immutable

@Immutable
class NavAction(
    val label: String,
    val shortcut: String? = null,
    val onClick: () -> Unit,
)
