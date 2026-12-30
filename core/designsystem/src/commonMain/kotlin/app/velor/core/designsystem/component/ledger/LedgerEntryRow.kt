package app.velor.core.designsystem.component.ledger

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.PreviewLightDark
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.component.badge.enums.DueUrgency
import app.velor.core.designsystem.component.badge.enums.StatusType
import app.velor.core.designsystem.component.flow.enums.FlowType
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ledger_entry_adjustment
import app.velor.core.designsystem.resources.ledger_entry_mark_paid
import app.velor.core.designsystem.resources.ledger_entry_mark_not_received
import app.velor.core.designsystem.resources.ledger_entry_mark_pending
import app.velor.core.designsystem.resources.ledger_entry_mark_received
import app.velor.core.designsystem.resources.ledger_entry_others
import app.velor.core.designsystem.resources.ledger_entry_transfer
import app.velor.core.designsystem.resources.status_paid
import app.velor.core.designsystem.resources.status_received
import app.velor.core.designsystem.util.dayShortMonthLabel
import kotlinx.datetime.LocalDate
import org.jetbrains.compose.resources.stringResource

@Composable
fun LedgerEntryRow(
    modifier: Modifier = Modifier,
    entry: LedgerEntry,
    note: String? = null,
    onPay: (() -> Unit)? = null,
    onMarkPending: (() -> Unit)? = null,
    leading: (@Composable () -> Unit)? = null,
    showDate: Boolean = false,
    currentYear: Int = entry.date.year,
    showPaidMark: Boolean = true,
    divider: Boolean = true,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = VelorTheme.colors
    val title = entry.displayTitle()
    val urgency = entry.dueUrgency()
    val markable = onMarkPending != null && entry.showsPaidMark
    val support = entry.supportLine(date = if (showDate) dayShortMonthLabel(entry.date, currentYear) else null)
    LedgerRow(
        modifier = modifier,
        sigla = entry.sigla,
        icon = entry.icon,
        flow = if (entry.kind == LedgerEntryKind.Transfer) FlowType.Transfer else null,
        leading = leading,
        title = title,
        supporting = support,
        amountCents = entry.amountCents,
        currencyCode = entry.currencyCode,
        amountType = entry.amountType(),
        status = entry.statusType(),
        statementMonth = entry.statementMonth,
        note = note,
        noteColor = when (urgency) {
            DueUrgency.Overdue -> colors.expense
            DueUrgency.Today -> colors.warning
            DueUrgency.Later -> Color.Unspecified
        },
        showSign = entry.signed,
        payDescription = entry.payDescription(title, markable),
        payStateDescription = entry.paidStateDescription().takeIf { markable },
        onPay = if (entry.canPay) onPay else null,
        onMarkPending = onMarkPending.takeIf { markable },
        urgency = urgency,
        resolved = showPaidMark && entry.showsPaidMark,
        unsent = entry.unsent,
        divider = divider,
        selected = selected,
        onClick = onClick,
    )
}

/** An installment on the statement already counts as paid. */
internal val LedgerEntry.isPaid: Boolean
    get() = status == LedgerEntryStatus.Settled || status == LedgerEntryStatus.OnInvoice ||
        status == LedgerEntryStatus.NextInvoicePaid

internal val LedgerEntry.showsPaidMark: Boolean
    get() = isPaid && kind != LedgerEntryKind.Adjustment

internal val LedgerEntry.countsInLaterMonth: Boolean
    get() = status == LedgerEntryStatus.NextInvoice || status == LedgerEntryStatus.NextInvoicePaid

@Composable
internal fun LedgerEntry.payDescription(title: String, markable: Boolean): String {
    val income = kind == LedgerEntryKind.Income
    return when {
        isPaid && markable -> stringResource(
            if (income) Res.string.ledger_entry_mark_not_received else Res.string.ledger_entry_mark_pending,
            title,
        )
        isPaid -> paidStateDescription()
        else -> stringResource(
            if (income) Res.string.ledger_entry_mark_received else Res.string.ledger_entry_mark_paid,
            title,
        )
    }
}

@Composable
internal fun LedgerEntry.paidStateDescription(): String =
    stringResource(if (kind == LedgerEntryKind.Income) Res.string.status_received else Res.string.status_paid)

@Composable
fun LedgerEntry.displayTitle(): String = when {
    kind == LedgerEntryKind.Adjustment -> stringResource(Res.string.ledger_entry_adjustment)
    description.isNotBlank() -> description
    kind == LedgerEntryKind.Transfer -> stringResource(Res.string.ledger_entry_transfer)
    else -> categoryName ?: stringResource(Res.string.ledger_entry_others)
}

private fun LedgerEntry.supportLine(date: String?): (@Composable () -> Unit)? {
    val category = categoryName?.takeIf {
        it.isNotBlank() && (kind == LedgerEntryKind.Expense || kind == LedgerEntryKind.Income)
    }
    val account = accountName.takeIf { showAccount && it.isNotBlank() }
        ?.let { LedgerAccountMark(it, accountLogoUrl, accountLogoShared) }
    val counter = counterAccountName?.takeIf { showAccount && kind == LedgerEntryKind.Transfer }
        ?.let { LedgerAccountMark(it, counterAccountLogoUrl, counterAccountLogoShared) }
    val repeats = installmentNumber != null && installmentCount != null || monthly
    if (date == null && category == null && account == null && counter == null && !repeats) return null
    return {
        LedgerSupportLine(
            category = date ?: category,
            categoryDescription = date?.let { listOfNotNull(it, category).joinToString() },
            account = account,
            transferTo = counter,
            installmentCurrent = installmentNumber,
            installmentTotal = installmentCount,
            monthly = monthly,
            yearly = yearly,
        )
    }
}

fun LedgerEntry.dueUrgency(): DueUrgency = when {
    status == LedgerEntryStatus.Overdue -> DueUrgency.Overdue
    dueToday -> DueUrgency.Today
    else -> DueUrgency.Later
}

fun LedgerEntry.amountType(): MoneyType = when {
    outOfCalc || countsInLaterMonth || kind == LedgerEntryKind.Adjustment -> MoneyType.Muted
    kind == LedgerEntryKind.Income -> MoneyType.Income
    else -> MoneyType.Neutral
}

fun LedgerEntry.statusType(): StatusType? = when {
    outOfCalc -> StatusType.OutOfCalc
    status == LedgerEntryStatus.AwaitingStatement -> StatusType.AwaitingStatement
    status == LedgerEntryStatus.OnInvoice -> StatusType.OnInvoice
    status == LedgerEntryStatus.NextInvoice -> StatusType.NextInvoice
    status == LedgerEntryStatus.NextInvoicePaid -> StatusType.NextInvoicePaid
    status == LedgerEntryStatus.Overdue -> StatusType.Overdue
    status == LedgerEntryStatus.Pending && dueToday ->
        if (kind == LedgerEntryKind.Income) StatusType.ReceivableToday else StatusType.DueToday
    status == LedgerEntryStatus.Pending ->
        if (kind == LedgerEntryKind.Income) StatusType.Receivable else StatusType.Pending
    else -> null
}

/** [StatusType.Received] for a settled income, [StatusType.Paid] for any other settled entry, else null. */
fun LedgerEntry.confirmedStatusType(): StatusType? = when {
    status != LedgerEntryStatus.Settled -> null
    kind == LedgerEntryKind.Income -> StatusType.Received
    else -> StatusType.Paid
}

@Composable
@PreviewLightDark
private fun Preview() {
    val entry = LedgerEntry(
        id = "1",
        kind = LedgerEntryKind.Expense,
        sigla = "me",
        description = "Mercado Zona Sul",
        categoryName = "Supermercado",
        accountName = "Banco Inter",
        counterAccountName = null,
        amountCents = -123456789,
        signed = true,
        date = LocalDate(2026, 12, 18),
        status = LedgerEntryStatus.Pending,
        installmentNumber = 4,
        installmentCount = 10,
        monthly = false,
        outOfCalc = false,
        canPay = true,
        simple = true,
        showAccount = true,
    )
    VelorTheme {
        Column(verticalArrangement = Arrangement.spacedBy(VelorTheme.spacing.md)) {
            listOf(320.dp, 360.dp).forEach { width ->
                Column(modifier = Modifier.width(width)) {
                    LedgerEntryRow(entry = entry, onPay = { }, onClick = { })
                    LedgerEntryRow(
                        entry = entry.copy(
                            id = "2",
                            accountName = "Inter",
                            accountLogoUrl = "https://example.com/inter.svg",
                            accountLogoShared = true,
                        ),
                        onPay = { },
                        onClick = { },
                    )
                    LedgerEntryRow(entry = entry, showDate = true, onPay = { }, onClick = { })
                    LedgerEntryRow(
                        entry = entry.copy(status = LedgerEntryStatus.Settled, canPay = false),
                        showDate = true,
                        currentYear = 2027,
                        showPaidMark = false,
                        onClick = { },
                    )
                    LedgerEntryRow(entry = entry.copy(id = "3", unsent = true), onPay = { }, onClick = { })
                    LedgerEntryRow(
                        entry = entry.copy(status = LedgerEntryStatus.AwaitingStatement),
                        onPay = { },
                        onClick = { },
                    )
                    listOf(
                        LedgerEntryStatus.OnInvoice,
                        LedgerEntryStatus.NextInvoice,
                        LedgerEntryStatus.NextInvoicePaid,
                    ).forEach { status ->
                        LedgerEntryRow(
                            entry = entry.copy(status = status, canPay = false, statementMonth = 1),
                            onClick = { },
                        )
                    }
                }
            }
        }
    }
}
