package app.velor.feature.home.presentation.ui.home.viewmodel

import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.pace.enums.Pace
import app.velor.core.designsystem.component.toast.stillOverdueIn
import app.velor.core.domain.finance.model.FinanceLimits
import app.velor.core.domain.finance.rule.CurrencyAmount
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

internal enum class HomeStatus { Loading, Ready, Error }

internal enum class DueKind { Overdue, Today, Upcoming, Statement }

internal data class ResolveItem(
    val entry: LedgerEntry,
    val due: DueKind,
    val dueDate: LocalDate,
    val statementMonth: YearMonth? = null,
)

internal data class TopCategory(val name: String?, val cents: Long, val percent: Int)

internal data class HomeAccount(
    val id: String,
    val sigla: String,
    val name: String,
    val logoUrl: String?,
    val institutionName: String?,
    val balanceCents: Long,
    val forecastCents: Long,
    val includeInTotal: Boolean,
    val currencyCode: String,
)

internal data class HomeUiState(
    val status: HomeStatus = HomeStatus.Loading,
    val syncAttention: Boolean = false,
    val alertsSupported: Boolean = false,
    val unreadAlerts: Int = 0,
    val explanationShown: Boolean = true,
    val hasSomethingToNotify: Boolean = false,
    val today: LocalDate? = null,
    val hasAccounts: Boolean = false,
    val currencyCode: String = FinanceLimits.DEFAULT_CURRENCY,
    val noPrincipalAccounts: Boolean = false,
    val otherCurrencies: List<CurrencyAmount> = emptyList(),
    val toResolveTotals: List<CurrencyAmount> = emptyList(),
    val balanceCents: Long = 0L,
    val incomeCents: Long = 0L,
    val expenseCents: Long = 0L,
    val pendingIncomeCents: Long = 0L,
    val pendingExpenseCents: Long = 0L,
    val freePerDayCents: Long = 0L,
    val pace: Pace? = null,
    val forecastResultCents: Long = 0L,
    val daysLeft: Int = 0,
    val rulerLevels: List<Float> = emptyList(),
    val dueDays: Set<Int> = emptySet(),
    val toResolve: List<ResolveItem> = emptyList(),
    val toResolveCount: Int = 0,
    val overdueCount: Int = 0,
    val todayCount: Int = 0,
    val laterCount: Int = 0,
    val accounts: List<HomeAccount> = emptyList(),
    val recent: List<LedgerEntry> = emptyList(),
    val topCategory: TopCategory? = null,
    val overduePayment: LedgerEntry? = null,
    val animateEntry: Boolean = true,
) {
    val entries get() = toResolve.map { it.entry } + recent

    val explanationPending
        get() = alertsSupported && !explanationShown && hasSomethingToNotify && status == HomeStatus.Ready

    fun refreshOverduePayment() = copy(overduePayment = overduePayment?.stillOverdueIn(entries))

    fun setLoading() = copy(status = HomeStatus.Loading)

    fun setError() = copy(status = HomeStatus.Error, overduePayment = null)
}
