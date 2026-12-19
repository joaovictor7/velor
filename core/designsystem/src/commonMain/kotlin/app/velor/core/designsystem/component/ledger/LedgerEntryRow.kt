package app.velor.core.designsystem.component.ledger

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.designsystem.component.badge.enums.StatusType
import app.velor.core.designsystem.component.money.enums.MoneyType
import app.velor.core.designsystem.resources.Res
import app.velor.core.designsystem.resources.ledger_entry_adjustment
import app.velor.core.designsystem.resources.ledger_entry_installment
import app.velor.core.designsystem.resources.ledger_entry_mark_paid
import app.velor.core.designsystem.resources.ledger_entry_mark_received
import app.velor.core.designsystem.resources.ledger_entry_monthly
import app.velor.core.designsystem.resources.ledger_entry_others
import app.velor.core.designsystem.resources.ledger_entry_transfer
import org.jetbrains.compose.resources.stringResource

private const val META_SEPARATOR = " · "
private const val TRANSFER_ARROW = " → "

/**
 * The one row every list of transactions uses; [onPay] is shown only while the entry can still be paid. A [note]
 * (when it is due, for instance) replaces the category line and the status badge, because it already says it.
 */
@Composable
fun LedgerEntryRow(
    modifier: Modifier = Modifier,
    entry: LedgerEntry,
    note: String? = null,
    onPay: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val title = entry.displayTitle()
    LedgerRow(
        modifier = modifier,
        sigla = entry.sigla,
        icon = entry.icon,
        title = title,
        meta = entry.displayMeta(),
        amountCents = entry.amountCents,
        amountType = entry.amountType(),
        status = entry.statusType(),
        note = note,
        noteColor = if (entry.status == LedgerEntryStatus.Overdue) VelorTheme.colors.expense else Color.Unspecified,
        showSign = entry.signed,
        payDescription = stringResource(
            if (entry.kind == LedgerEntryKind.Income) {
                Res.string.ledger_entry_mark_received
            } else {
                Res.string.ledger_entry_mark_paid
            },
            title,
        ),
        onPay = if (entry.canPay) onPay else null,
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

@Composable
private fun LedgerEntry.displayMeta(): String? {
    val first = when (kind) {
        LedgerEntryKind.Transfer ->
            listOfNotNull(accountName, counterAccountName).joinToString(TRANSFER_ARROW).takeIf { showAccount }
        LedgerEntryKind.Adjustment -> accountName.takeIf { showAccount }
        else -> listOfNotNull(categoryName, accountName.takeIf { showAccount }).joinToString(META_SEPARATOR)
    }
    return listOfNotNull(first?.takeIf { it.isNotBlank() }, repetitionText()).joinToString(META_SEPARATOR)
        .takeIf { it.isNotBlank() }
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
    status == LedgerEntryStatus.Pending ->
        if (kind == LedgerEntryKind.Income) StatusType.Receivable else StatusType.Pending
    else -> null
}
