package app.velor.core.designsystem.component.badge

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.PreviewLightDark
import app.velor.core.designsystem.component.badge.enums.StatusType
import app.velor.core.designsystem.component.text.Text
import app.velor.core.designsystem.component.text.enums.TextVariant
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.due_today
import app.velor.core.designsystem.resources.ic_alert
import app.velor.core.designsystem.resources.ic_check
import app.velor.core.designsystem.resources.ic_clock
import app.velor.core.designsystem.resources.ic_invoice
import app.velor.core.designsystem.resources.ic_out_of_calc
import app.velor.core.designsystem.resources.status_not_counted
import app.velor.core.designsystem.resources.status_on_invoice
import app.velor.core.designsystem.resources.status_overdue
import app.velor.core.designsystem.resources.status_out_of_calc
import app.velor.core.designsystem.resources.status_paid
import app.velor.core.designsystem.resources.status_pending
import app.velor.core.designsystem.resources.status_receivable
import app.velor.core.designsystem.resources.status_received
import app.velor.core.designsystem.theme.VelorTheme
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val iconSize = VelorTheme.sizing.iconSm
private val gap = VelorTheme.spacing.xxs
private val pillStartPadding = VelorTheme.spacing.xxs
private val pillEndPadding = VelorTheme.spacing.xs
private val pillVerticalPadding = VelorTheme.spacing.xxs

/**
 * Symbol and text for the state of an entry, so the colour is never the only cue. With [pill] it gets a soft
 * background (for the detail) and the long label of [StatusType.OutOfCalc]; the text stays in ink on the neutral ones.
 */
@Composable
fun StatusBadge(
    modifier: Modifier = Modifier,
    status: StatusType,
    pill: Boolean = false,
) {
    val color = status.color()
    val text = if (pill) status.label() else status.listLabel()
    if (pill) {
        val neutral = status.softBackground() == VelorTheme.colors.surface2
        Row(
            modifier = modifier
                .background(status.softBackground(), RoundedCornerShape(VelorTheme.radius.full))
                .padding(start = pillStartPadding, end = pillEndPadding)
                .padding(vertical = pillVerticalPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            StatusSymbol(status = status, color = color)
            Text(
                text = text,
                variant = TextVariant.MonoSmall,
                color = if (neutral) VelorTheme.colors.ink else color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    } else {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(gap),
        ) {
            StatusSymbol(status = status, color = color)
            Text(
                text = text,
                variant = TextVariant.MonoSmall,
                color = color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun StatusSymbol(status: StatusType, color: Color) {
    Icon(
        modifier = Modifier.size(iconSize),
        painter = painterResource(status.icon()),
        contentDescription = null,
        tint = color,
    )
}

private fun StatusType.icon(): DrawableResource = when (this) {
    StatusType.Paid, StatusType.Received -> Res.drawable.ic_check
    StatusType.Pending, StatusType.Receivable, StatusType.DueToday -> Res.drawable.ic_clock
    StatusType.Overdue -> Res.drawable.ic_alert
    StatusType.OnInvoice -> Res.drawable.ic_invoice
    StatusType.OutOfCalc -> Res.drawable.ic_out_of_calc
}

@Composable
private fun StatusType.color(): Color {
    val colors = VelorTheme.colors
    return when (this) {
        StatusType.Paid, StatusType.Received -> colors.flowIncome
        StatusType.Overdue -> colors.expense
        StatusType.DueToday -> colors.warning
        StatusType.OnInvoice -> colors.accent
        StatusType.Pending, StatusType.Receivable, StatusType.OutOfCalc -> colors.muted
    }
}

@Composable
private fun StatusType.softBackground(): Color {
    val colors = VelorTheme.colors
    return when (this) {
        StatusType.Paid, StatusType.Received -> colors.successSoft
        StatusType.Overdue -> colors.dangerSoft
        StatusType.DueToday -> colors.warningSoft
        StatusType.Pending, StatusType.Receivable, StatusType.OnInvoice, StatusType.OutOfCalc -> colors.surface2
    }
}

@Composable
private fun StatusType.listLabel(): String =
    if (this == StatusType.OutOfCalc) stringResource(Res.string.status_not_counted) else label()

@Composable
internal fun StatusType.label(): String = stringResource(
    when (this) {
        StatusType.Paid -> Res.string.status_paid
        StatusType.Received -> Res.string.status_received
        StatusType.Pending -> Res.string.status_pending
        StatusType.Receivable -> Res.string.status_receivable
        StatusType.Overdue -> Res.string.status_overdue
        StatusType.OnInvoice -> Res.string.status_on_invoice
        StatusType.OutOfCalc -> Res.string.status_out_of_calc
        StatusType.DueToday -> Res.string.due_today
    }
)

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            StatusType.entries.forEach { StatusBadge(status = it) }
            StatusType.entries.forEach { StatusBadge(status = it, pill = true) }
        }
    }
}
