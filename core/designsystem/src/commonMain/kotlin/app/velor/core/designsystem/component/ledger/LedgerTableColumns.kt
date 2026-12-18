package app.velor.core.designsystem.component.ledger

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.velor.core.designsystem.component.ledger.enums.LedgerTableLevel

internal val tableRowHorizontalPadding = 16.dp
internal val tableColumnGap = 12.dp
internal val tableSiglaColumn = 36.dp
internal val tablePayColumn = 40.dp

internal class LedgerTableColumns(
    val category: Dp,
    val account: Dp,
    val status: Dp,
    val amount: Dp,
)

internal fun LedgerTableLevel.columns(): LedgerTableColumns = when (this) {
    LedgerTableLevel.Wide -> LedgerTableColumns(category = 150.dp, account = 120.dp, status = 150.dp, amount = 140.dp)
    LedgerTableLevel.Medium -> LedgerTableColumns(category = 0.dp, account = 100.dp, status = 120.dp, amount = 112.dp)
    LedgerTableLevel.Narrow -> LedgerTableColumns(category = 0.dp, account = 0.dp, status = 0.dp, amount = 112.dp)
}
