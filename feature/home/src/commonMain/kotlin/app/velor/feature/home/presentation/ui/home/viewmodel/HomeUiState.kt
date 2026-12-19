package app.velor.feature.home.presentation.ui.home.viewmodel

import app.velor.core.designsystem.component.ledger.LedgerEntry
import app.velor.core.designsystem.component.pace.enums.Pace
import kotlinx.datetime.LocalDate

internal enum class HomeStatus { Loading, Ready, Error }

internal enum class DueKind { Overdue, Today, Upcoming }

internal data class ResolveItem(val entry: LedgerEntry, val due: DueKind)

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
)

internal data class HomeUiState(
    val status: HomeStatus = HomeStatus.Loading,
    val today: LocalDate? = null,
    val hasAccounts: Boolean = false,
    val balanceCents: Long = 0L,
    val incomeCents: Long = 0L,
    val expenseCents: Long = 0L,
    val freePerDayCents: Long = 0L,
    val overspent: Boolean = false,
    val pace: Pace = Pace.Calm,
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
) {
    fun setLoading() = copy(status = HomeStatus.Loading)

    fun setError() = copy(status = HomeStatus.Error)
}
