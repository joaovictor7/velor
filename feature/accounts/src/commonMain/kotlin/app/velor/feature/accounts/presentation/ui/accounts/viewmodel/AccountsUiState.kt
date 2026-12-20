package app.velor.feature.accounts.presentation.ui.accounts.viewmodel

import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.model.Institution
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.accountShares
import app.velor.core.domain.finance.rule.totalForecastChange
import app.velor.feature.accounts.presentation.mapper.AccountItem
import app.velor.feature.accounts.presentation.mapper.toItem
import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearMonth

internal enum class AccountsStatus { Loading, Ready, Error }

internal data class CurrencyGroup(
    val currency: String,
    val items: List<AccountItem>,
    val totalBalanceCents: Long,
) {
    val showTotal get() = items.size > 1 && items.any { it.includeInTotal }
}

internal data class AccountsUiState(
    val status: AccountsStatus = AccountsStatus.Loading,
    val principalCurrency: String = FinanceLimits.DEFAULT_CURRENCY,
    val hasPrincipalAccounts: Boolean = false,
    val hasUnreadRecords: Boolean = false,
    val totalBalanceCents: Long = 0L,
    val totalForecastCents: Long = 0L,
    val totalForecastChangeCents: Long? = null,
    val forecastDate: LocalDate? = null,
    val active: List<AccountItem> = emptyList(),
    val otherGroups: List<CurrencyGroup> = emptyList(),
    val archived: List<AccountItem> = emptyList(),
) {
    val isEmpty get() = active.isEmpty() && otherGroups.isEmpty() && archived.isEmpty()

    fun setLoading() = copy(status = AccountsStatus.Loading)

    fun setError() = copy(status = AccountsStatus.Error)

    fun setAccounts(ledger: Ledger, institutions: Map<String, Institution>): AccountsUiState {
        val shares = ledger.accountShares()
        val items = ledger.accounts.map { it.toItem(ledger, institutions, shares[it.id]) }
            .sortedBy { it.name.lowercase() }
        val principal = ledger.principalCurrency
        val activeItems = items.filterNot { it.archived }
        return copy(
            status = AccountsStatus.Ready,
            principalCurrency = principal,
            hasPrincipalAccounts = activeItems.any { it.currency == principal },
            hasUnreadRecords = ledger.unreadRecords > 0,
            totalBalanceCents = ledger.totalBalance(),
            totalForecastCents = ledger.totalForecast(),
            totalForecastChangeCents = ledger.totalForecastChange(),
            forecastDate = ledger.today.yearMonth.lastDay,
            active = activeItems.filter { it.currency == principal },
            otherGroups = activeItems.filter { it.currency != principal }
                .groupBy { it.currency }
                .entries
                .sortedBy { it.key }
                .map { (currency, group) -> CurrencyGroup(currency, group, ledger.totalBalance(currency)) },
            archived = items.filter { it.archived },
        )
    }
}
