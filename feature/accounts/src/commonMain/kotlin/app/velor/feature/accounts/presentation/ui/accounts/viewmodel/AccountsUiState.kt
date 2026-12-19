package app.velor.feature.accounts.presentation.ui.accounts.viewmodel

import app.velor.core.domain.finance.model.Institution
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.accountShares
import app.velor.core.domain.finance.rule.totalForecastChange
import app.velor.feature.accounts.presentation.mapper.AccountItem
import app.velor.feature.accounts.presentation.mapper.toItem
import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearMonth

internal enum class AccountsStatus { Loading, Ready, Error }

internal data class AccountsUiState(
    val status: AccountsStatus = AccountsStatus.Loading,
    val totalBalanceCents: Long = 0L,
    val totalForecastCents: Long = 0L,
    val totalForecastChangeCents: Long? = null,
    val forecastDate: LocalDate? = null,
    val active: List<AccountItem> = emptyList(),
    val archived: List<AccountItem> = emptyList(),
) {
    val isEmpty get() = active.isEmpty() && archived.isEmpty()

    fun setLoading() = copy(status = AccountsStatus.Loading)

    fun setError() = copy(status = AccountsStatus.Error)

    fun setAccounts(ledger: Ledger, institutions: Map<String, Institution>): AccountsUiState {
        val shares = ledger.accountShares()
        val items = ledger.accounts.map { it.toItem(ledger, institutions, shares[it.id]) }
            .sortedBy { it.name.lowercase() }
        return copy(
            status = AccountsStatus.Ready,
            totalBalanceCents = ledger.totalBalance(),
            totalForecastCents = ledger.totalForecast(),
            totalForecastChangeCents = ledger.totalForecastChange(),
            forecastDate = ledger.today.yearMonth.lastDay,
            active = items.filterNot { it.archived },
            archived = items.filter { it.archived },
        )
    }
}
