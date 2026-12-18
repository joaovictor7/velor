package app.velor.core.designsystem.component.ledger.enums

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

private val wideMinWidth = 840.dp
private val mediumMinWidth = 620.dp

enum class LedgerTableLevel(
    internal val showCategory: Boolean,
    internal val showAccount: Boolean,
    internal val showStatus: Boolean,
) {
    Wide(showCategory = true, showAccount = true, showStatus = true),
    Medium(showCategory = false, showAccount = true, showStatus = true),
    Narrow(showCategory = false, showAccount = false, showStatus = false);

    companion object {
        fun fromWidth(width: Dp): LedgerTableLevel = when {
            width >= wideMinWidth -> Wide
            width >= mediumMinWidth -> Medium
            else -> Narrow
        }
    }
}
