package app.velor.core.designsystem.component.badge

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import app.velor.core.designsystem.component.badge.enums.DueUrgency
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.due_later
import app.velor.core.designsystem.resources.due_overdue
import app.velor.core.designsystem.resources.due_today
import app.velor.core.designsystem.resources.receivable_today
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.stringResource

@Composable
internal fun DueUrgency.background(): Color {
    val colors = VelorTheme.colors
    return when (this) {
        DueUrgency.Overdue -> colors.dangerSoft
        DueUrgency.Today -> colors.warningSoft
        DueUrgency.Later -> colors.surface2
    }
}

@Composable
internal fun DueUrgency.foreground(): Color {
    val colors = VelorTheme.colors
    return when (this) {
        DueUrgency.Overdue -> colors.expense
        DueUrgency.Today -> colors.warning
        DueUrgency.Later -> colors.muted
    }
}

@Composable
internal fun DueUrgency.label(income: Boolean): String = stringResource(
    when (this) {
        DueUrgency.Overdue -> Res.string.due_overdue
        DueUrgency.Today -> if (income) Res.string.receivable_today else Res.string.due_today
        DueUrgency.Later -> Res.string.due_later
    },
)
