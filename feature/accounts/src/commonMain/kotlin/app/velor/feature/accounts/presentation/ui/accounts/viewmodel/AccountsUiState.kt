package app.velor.feature.accounts.presentation.ui.accounts.viewmodel

import app.velor.core.domain.finance.model.InstitutionCatalog
import app.velor.core.domain.finance.rule.Ledger
import app.velor.feature.accounts.presentation.mapper.AccountItem
import app.velor.feature.accounts.presentation.mapper.byIspb
import app.velor.feature.accounts.presentation.mapper.toItem
import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearMonth

internal enum class AccountsStatus { Loading, Ready, Error }

internal data class AccountsUiState(
    val status: AccountsStatus = AccountsStatus.Loading,
    val totalBalanceCents: Long = 0L,
    val totalForecastCents: Long = 0L,
    val forecastDate: LocalDate? = null,
    val active: List<AccountItem> = emptyList(),
    val archived: List<AccountItem> = emptyList(),
) {
    val isEmpty get() = active.isEmpty() && archived.isEmpty()

    fun setLoading() = copy(status = AccountsStatus.Loading)

    fun setError() = copy(status = AccountsStatus.Error)

    fun setAccounts(ledger: Ledger, catalog: InstitutionCatalog): AccountsUiState {
        val institutions = catalog.byIspb()
        val items = ledger.accounts.map { it.toItem(ledger, institutions) }.sortedBy { it.name.lowercase() }
        return copy(
            status = AccountsStatus.Ready,
            totalBalanceCents = ledger.totalBalance(),
            totalForecastCents = ledger.totalForecast(),
            forecastDate = ledger.today.yearMonth.lastDay,
            active = items.filterNot { it.archived },
            archived = items.filter { it.archived },
        )
    }
}
