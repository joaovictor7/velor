package app.velor.feature.transactions.presentation.ui.ledger

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.ledger.LedgerEntryRow
import app.velor.core.designsystem.component.ledger.LedgerEntryTableRow
import app.velor.core.designsystem.component.ledger.enums.LedgerTableLevel

@Composable
internal fun GroupEntryRow(
    modifier: Modifier = Modifier,
    entry: LedgerEntry,
    onPay: () -> Unit,
    onMarkPending: () -> Unit,
    divider: Boolean = true,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    LedgerEntryRow(
        modifier = modifier,
        entry = entry,
        showDate = true,
        onPay = onPay,
        onMarkPending = onMarkPending,
        divider = divider,
        selected = selected,
        onClick = onClick,
    )
}

@Composable
internal fun GroupEntryTableRow(
    modifier: Modifier = Modifier,
    level: LedgerTableLevel,
    entry: LedgerEntry,
    onPay: () -> Unit,
    onMarkPending: () -> Unit,
    divider: Boolean = true,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    LedgerEntryTableRow(
        modifier = modifier,
        level = level,
        entry = entry,
        showDate = true,
        onPay = onPay,
        onMarkPending = onMarkPending,
        divider = divider,
        selected = selected,
        onClick = onClick,
    )
}
