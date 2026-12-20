package app.velor.core.domain.finance.sync

import kotlin.time.Duration
import kotlin.time.Duration.Companion.hours
import kotlin.time.Instant

enum class SyncPhase { Synced, Pending, Running, Offline, Failed, EmailNotVerified, UpdateRequired }

enum class SyncFailure { Server, RateLimited, Session, InvalidItems }

data class SyncStatus(
    val phase: SyncPhase,
    val sendable: Int,
    val lastSuccessAt: Instant?,
    val failure: SyncFailure? = null,
    val needsAttention: Boolean = false,
)

val SYNC_STALE_AFTER: Duration = 24.hours

/**
 * The warning dot: on after a failure or when the app must be updated, or when changes a run can send have waited
 * [staleAfter] or more since the last successful run. Without a successful run there is no age to measure, so only the
 * failure cases count.
 */
fun needsSyncAttention(
    phase: SyncPhase,
    sendable: Int,
    lastSuccessAt: Instant?,
    now: Instant,
    staleAfter: Duration = SYNC_STALE_AFTER,
): Boolean {
    if (phase == SyncPhase.Failed || phase == SyncPhase.UpdateRequired) return true
    return sendable > 0 && lastSuccessAt != null && now - lastSuccessAt >= staleAfter
}
