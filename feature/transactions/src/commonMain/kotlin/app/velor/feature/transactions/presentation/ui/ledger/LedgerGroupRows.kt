package app.velor.feature.transactions.presentation.ui.ledger

import androidx.compose.runtime.Composable
import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.ledger.LedgerEntryRow
import app.velor.core.designsystem.component.ledger.LedgerEntryTableRow
import app.velor.core.designsystem.component.ledger.enums.LedgerTableLevel

@Composable
internal fun GroupEntryRow(entry: LedgerEntry, onPay: () -> Unit, onClick: () -> Unit) {
    LedgerEntryRow(entry = entry, showDate = true, onPay = onPay, onClick = onClick)
}

@Composable
internal fun GroupEntryTableRow(level: LedgerTableLevel, entry: LedgerEntry, onPay: () -> Unit, onClick: () -> Unit) {
    LedgerEntryTableRow(level = level, entry = entry, showDate = true, onPay = onPay, onClick = onClick)
}
