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
import app.velor.core.designsystem.resources.ic_invoice_next
import app.velor.core.designsystem.resources.ic_out_of_calc
import app.velor.core.designsystem.resources.receivable_today
import app.velor.core.designsystem.resources.status_awaiting_statement
import app.velor.core.designsystem.resources.status_invoice_of_month
import app.velor.core.designsystem.resources.status_next_invoice
import app.velor.core.designsystem.resources.status_not_counted
import app.velor.core.designsystem.resources.status_on_invoice
import app.velor.core.designsystem.resources.status_overdue
import app.velor.core.designsystem.resources.status_out_of_calc
import app.velor.core.designsystem.resources.status_paid
import app.velor.core.designsystem.resources.status_pending
import app.velor.core.designsystem.resources.status_receivable
import app.velor.core.designsystem.resources.status_received
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.util.shortMonthName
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
 * [statementMonth] (1 to 12) names the statement of [StatusType.NextInvoice] and [StatusType.NextInvoicePaid];
 * the check of the paid one comes only in the [pill], because in the lists the row already has it.
 */
@Composable
fun StatusBadge(
    modifier: Modifier = Modifier,
    status: StatusType,
    pill: Boolean = false,
    statementMonth: Int? = null,
) {
    val color = status.color()
    val text = if (pill) status.label(statementMonth) else status.listLabel(statementMonth)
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
            StatusSymbol(status = status, color = color, pill = true)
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
            StatusSymbol(status = status, color = color, pill = false)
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
private fun StatusSymbol(status: StatusType, color: Color, pill: Boolean) {
    val paidOnNextInvoice = pill && status == StatusType.NextInvoicePaid
    Icon(
        modifier = Modifier.size(iconSize),
        painter = painterResource(if (paidOnNextInvoice) Res.drawable.ic_check else status.icon()),
        contentDescription = when {
            paidOnNextInvoice -> stringResource(Res.string.status_paid)
            status == StatusType.AwaitingStatement -> stringResource(Res.string.status_awaiting_statement)
            else -> null
        },
        tint = color,
    )
}

private fun StatusType.icon(): DrawableResource = when (this) {
    StatusType.Paid, StatusType.Received -> Res.drawable.ic_check
    StatusType.Pending, StatusType.Receivable, StatusType.DueToday,
    StatusType.ReceivableToday,
    -> Res.drawable.ic_clock
    StatusType.Overdue -> Res.drawable.ic_alert
    StatusType.OnInvoice, StatusType.AwaitingStatement -> Res.drawable.ic_invoice
    StatusType.NextInvoice, StatusType.NextInvoicePaid -> Res.drawable.ic_invoice_next
    StatusType.OutOfCalc -> Res.drawable.ic_out_of_calc
}

@Composable
private fun StatusType.color(): Color {
    val colors = VelorTheme.colors
    return when (this) {
        StatusType.Paid, StatusType.Received, StatusType.NextInvoicePaid -> colors.flowIncome
        StatusType.Overdue -> colors.expense
        StatusType.DueToday, StatusType.ReceivableToday -> colors.warning
        StatusType.OnInvoice -> colors.accent
        StatusType.Pending, StatusType.AwaitingStatement, StatusType.Receivable, StatusType.NextInvoice,
        StatusType.OutOfCalc -> colors.muted
    }
}

@Composable
private fun StatusType.softBackground(): Color {
    val colors = VelorTheme.colors
    return when (this) {
        StatusType.Paid, StatusType.Received, StatusType.NextInvoicePaid -> colors.successSoft
        StatusType.Overdue -> colors.dangerSoft
        StatusType.DueToday, StatusType.ReceivableToday -> colors.warningSoft
        StatusType.Pending, StatusType.AwaitingStatement, StatusType.Receivable, StatusType.OnInvoice,
        StatusType.NextInvoice, StatusType.OutOfCalc -> colors.surface2
    }
}

@Composable
private fun StatusType.listLabel(statementMonth: Int?): String =
    if (this == StatusType.OutOfCalc) stringResource(Res.string.status_not_counted) else label(statementMonth)

@Composable
internal fun StatusType.label(statementMonth: Int? = null): String = when (this) {
    StatusType.NextInvoice, StatusType.NextInvoicePaid ->
        if (statementMonth == null) {
            stringResource(Res.string.status_next_invoice)
        } else {
            stringResource(Res.string.status_invoice_of_month, shortMonthName(statementMonth).lowercase())
        }
    StatusType.Paid -> stringResource(Res.string.status_paid)
    StatusType.Received -> stringResource(Res.string.status_received)
    StatusType.Pending, StatusType.AwaitingStatement -> stringResource(Res.string.status_pending)
    StatusType.Receivable -> stringResource(Res.string.status_receivable)
    StatusType.Overdue -> stringResource(Res.string.status_overdue)
    StatusType.OnInvoice -> stringResource(Res.string.status_on_invoice)
    StatusType.OutOfCalc -> stringResource(Res.string.status_out_of_calc)
    StatusType.DueToday -> stringResource(Res.string.due_today)
    StatusType.ReceivableToday -> stringResource(Res.string.receivable_today)
}

@Composable
@PreviewLightDark
private fun Preview() {
    VelorTheme {
        Column(
            modifier = Modifier.padding(VelorTheme.spacing.md),
            verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
        ) {
            StatusType.entries.forEach { StatusBadge(status = it, statementMonth = 1) }
            StatusType.entries.forEach { StatusBadge(status = it, pill = true, statementMonth = 1) }
        }
    }
}
