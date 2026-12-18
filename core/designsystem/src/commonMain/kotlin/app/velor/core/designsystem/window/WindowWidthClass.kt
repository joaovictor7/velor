package app.velor.core.designsystem.window

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val mediumMinWidth = 600.dp
private val expandedMinWidth = 1200.dp

enum class WindowWidthClass {
    Compact,
    Medium,
    Expanded;

    companion object {
        fun fromWidth(width: Dp): WindowWidthClass = when {
            width < mediumMinWidth -> Compact
            width < expandedMinWidth -> Medium
            else -> Expanded
        }
    }
}

internal val WindowWidthClass.contentPadding: Dp
    get() = when (this) {
        WindowWidthClass.Compact -> 20.dp
        WindowWidthClass.Medium -> 24.dp
        WindowWidthClass.Expanded -> 36.dp
    }
