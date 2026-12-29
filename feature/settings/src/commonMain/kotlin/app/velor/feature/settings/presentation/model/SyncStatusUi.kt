package app.velor.feature.settings.presentation.model

import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.sync.PendingByType
import app.velor.core.domain.finance.sync.SyncFailure
import app.velor.core.domain.finance.sync.SyncPhase
import app.velor.core.domain.finance.sync.SyncStatus
import app.velor.core.domain.finance.usecase.ObserveSyncStatusUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.toLocalDateTime

internal data class LastSync(val date: LocalDate, val hour: Int, val minute: Int, val today: Boolean)

internal enum class PendingKind { Entries, Accounts, Categories, Tags }

internal data class PendingItem(val kind: PendingKind, val count: Int)

internal data class SyncStatusUi(
    val phase: SyncPhase,
    val failure: SyncFailure?,
    val sendable: Int,
    val lastSync: LastSync?,
    val attention: Boolean,
    val byType: PendingByType = PendingByType(),
    val unsendable: Int = 0,
) {
    val pendingItems: List<PendingItem>
        get() = listOf(
            PendingItem(PendingKind.Entries, byType.entries),
            PendingItem(PendingKind.Accounts, byType.accounts),
            PendingItem(PendingKind.Categories, byType.categories),
            PendingItem(PendingKind.Tags, byType.tags),
        ).filter { it.count > 0 }
}

internal fun SyncStatus.toUi(today: LocalDate, zone: TimeZone) = SyncStatusUi(
    phase = phase,
    failure = failure,
    sendable = sendable,
    lastSync = lastSuccessAt?.toLocalDateTime(zone)?.let {
        LastSync(it.date, it.hour, it.minute, today = it.date == today)
    },
    attention = needsAttention,
    byType = byType,
    unsendable = unsendable,
)

internal fun ObserveSyncStatusUseCase.observeUi(clock: FinanceClock): Flow<SyncStatusUi> {
    val zone = TimeZoneContext.System.currentTimeZone()
    return combine(observe(), clock.observeToday()) { status, today -> status.toUi(today, zone) }
}
