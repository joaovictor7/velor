package app.velor.feature.transactions.presentation.ui.ledger

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.velor.core.designsystem.component.chip.Chip
import app.velor.core.designsystem.resources.ic_clock
import app.velor.core.designsystem.resources.ic_flow_expense
import app.velor.core.designsystem.resources.ic_flow_income
import app.velor.core.designsystem.theme.VelorTheme
import app.velor.core.domain.finance.rule.StatementFilter
import app.velor.feature.transactions.resources.Res
import app.velor.feature.transactions.resources.ledger_filter_all
import app.velor.feature.transactions.resources.ledger_filter_expense
import app.velor.feature.transactions.resources.ledger_filter_income
import app.velor.feature.transactions.resources.ledger_filter_to_resolve
import org.jetbrains.compose.resources.stringResource
import app.velor.core.designsystem.resources.Res as DesignSystemRes

@Composable
internal fun LedgerFilters(
    modifier: Modifier = Modifier,
    selected: StatementFilter,
    onSelect: (StatementFilter) -> Unit,
) {
    Row(
        modifier = modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(VelorTheme.spacing.xs),
    ) {
        StatementFilter.entries.forEach { filter ->
            Chip(
                text = stringResource(
                    when (filter) {
                        StatementFilter.ALL -> Res.string.ledger_filter_all
                        StatementFilter.TO_RESOLVE -> Res.string.ledger_filter_to_resolve
                        StatementFilter.INCOME -> Res.string.ledger_filter_income
                        StatementFilter.EXPENSE -> Res.string.ledger_filter_expense
                    },
                ),
                selected = filter == selected,
                leadingIcon = when (filter) {
                    StatementFilter.ALL -> null
                    StatementFilter.TO_RESOLVE -> DesignSystemRes.drawable.ic_clock
                    StatementFilter.INCOME -> DesignSystemRes.drawable.ic_flow_income
                    StatementFilter.EXPENSE -> DesignSystemRes.drawable.ic_flow_expense
                },
                iconTint = when (filter) {
                    StatementFilter.INCOME -> VelorTheme.colors.flowIncome
                    StatementFilter.EXPENSE -> VelorTheme.colors.flowExpense
                    else -> VelorTheme.colors.muted
                },
                onClick = { onSelect(filter) },
            )
        }
    }
}
