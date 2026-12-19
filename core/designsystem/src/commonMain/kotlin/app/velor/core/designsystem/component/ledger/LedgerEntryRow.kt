package app.velor.core.designsystem.component.ledger

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.component.badge.enums.DueUrgency
import app.velor.core.designsystem.component.badge.enums.StatusType
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ledger_entry_adjustment
import app.velor.core.designsystem.resources.ledger_entry_installment
import app.velor.core.designsystem.resources.ledger_entry_mark_paid
import app.velor.core.designsystem.resources.ledger_entry_mark_received
import app.velor.core.designsystem.resources.ledger_entry_monthly
import app.velor.core.designsystem.resources.ledger_entry_others
import app.velor.core.designsystem.resources.ledger_entry_transfer
import app.velor.core.designsystem.resources.status_paid
import app.velor.core.designsystem.resources.status_received
import org.jetbrains.compose.resources.stringResource

/**
 * The one row every list of transactions uses; [onPay] is shown only while the entry can still be paid. A [note]
 * (when it is due, for instance) replaces the supporting line and the status badge, because it already says it.
 * [leading] replaces the mark of the entry (a due-day badge, for instance); [reservePayColumn] false drops the free
 * space kept for the pay button on rows that have none.
 */
@Composable
fun LedgerEntryRow(
    modifier: Modifier = Modifier,
    entry: LedgerEntry,
    note: String? = null,
    onPay: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    reservePayColumn: Boolean = true,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val title = entry.displayTitle()
    val urgency = entry.dueUrgency()
    val income = entry.kind == LedgerEntryKind.Income
    val support = entry.supportLine()
    LedgerRow(
        modifier = modifier,
        sigla = entry.sigla,
        icon = entry.icon,
        flow = if (entry.kind == LedgerEntryKind.Transfer) FlowType.Transfer else null,
        leading = leading,
        title = title,
        supporting = support,
        amountCents = entry.amountCents,
        amountType = entry.amountType(),
        status = entry.statusType(),
        note = note,
        noteColor = when (urgency) {
            DueUrgency.Overdue -> colors.expense
            DueUrgency.Today -> colors.warning
            DueUrgency.Later -> Color.Unspecified
        },
        showSign = entry.signed,
        payDescription = if (entry.status == LedgerEntryStatus.Settled) {
            stringResource(if (income) Res.string.status_received else Res.string.status_paid)
        } else {
            stringResource(
                if (income) Res.string.ledger_entry_mark_received else Res.string.ledger_entry_mark_paid,
                title,
            )
        },
        onPay = if (entry.canPay) onPay else null,
        urgency = urgency,
        resolved = entry.status == LedgerEntryStatus.Settled,
        reservePayColumn = reservePayColumn,
        onClick = onClick,
    )
}

@Composable
fun LedgerEntry.displayTitle(): String = when {
    kind == LedgerEntryKind.Adjustment -> stringResource(Res.string.ledger_entry_adjustment)
    description.isNotBlank() -> description
    kind == LedgerEntryKind.Transfer -> stringResource(Res.string.ledger_entry_transfer)
    else -> categoryName ?: stringResource(Res.string.ledger_entry_others)
}

@Composable
fun LedgerEntry.repetitionText(): String? = when {
    installmentNumber != null && installmentCount != null ->
        stringResource(Res.string.ledger_entry_installment, installmentNumber, installmentCount)
    monthly -> stringResource(Res.string.ledger_entry_monthly)
    else -> null
}

private fun LedgerEntry.supportLine(): (@Composable () -> Unit)? {
    val category = categoryName?.takeIf {
        it.isNotBlank() && (kind == LedgerEntryKind.Expense || kind == LedgerEntryKind.Income)
    }
    val account = accountName.takeIf { showAccount && it.isNotBlank() }
        ?.let { LedgerAccountMark(it, accountLogoUrl) }
    val counter = counterAccountName?.takeIf { showAccount && kind == LedgerEntryKind.Transfer }
        ?.let { LedgerAccountMark(it, counterAccountLogoUrl) }
    val repeats = installmentNumber != null && installmentCount != null || monthly
    if (category == null && account == null && counter == null && !repeats) return null
    return {
        LedgerSupportLine(
            category = category,
            account = account,
            transferTo = counter,
            installmentCurrent = installmentNumber,
            installmentTotal = installmentCount,
            monthly = monthly,
        )
    }
}

fun LedgerEntry.dueUrgency(): DueUrgency = when {
    status == LedgerEntryStatus.Overdue -> DueUrgency.Overdue
    dueToday -> DueUrgency.Today
    else -> DueUrgency.Later
}

fun LedgerEntry.amountType(): MoneyType = when {
    outOfCalc || kind == LedgerEntryKind.Adjustment -> MoneyType.Muted
    kind == LedgerEntryKind.Income -> MoneyType.Income
    else -> MoneyType.Neutral
}

fun LedgerEntry.statusType(): StatusType? = when {
    outOfCalc -> StatusType.OutOfCalc
    status == LedgerEntryStatus.OnInvoice -> StatusType.OnInvoice
    status == LedgerEntryStatus.Overdue -> StatusType.Overdue
    status == LedgerEntryStatus.Pending && dueToday -> StatusType.DueToday
    status == LedgerEntryStatus.Pending ->
        if (kind == LedgerEntryKind.Income) StatusType.Receivable else StatusType.Pending
    else -> null
}
