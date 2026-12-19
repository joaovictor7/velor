package app.velor.feature.transactions.presentation.mapper

import app.velor.core.designsystem.component.badge.enums.StatusType
import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.ledger.confirmedStatusType
import app.velor.core.designsystem.component.ledger.statusType

internal fun LedgerEntry.detailStatuses(): List<StatusType> = listOfNotNull(
    copy(outOfCalc = false).let { it.statusType() ?: it.confirmedStatusType() },
    StatusType.OutOfCalc.takeIf { outOfCalc },
)
