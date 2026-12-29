package app.velor.core.domain.finance.repository

import app.velor.core.domain.finance.exchange.StorageOwner
import app.velor.core.domain.finance.sync.CursorAdvance
import app.velor.core.domain.finance.sync.PendingBatch
import app.velor.core.domain.finance.sync.PendingIds
import app.velor.core.domain.finance.sync.SentRow
import app.velor.core.domain.finance.sync.SentRows
import app.velor.core.domain.finance.sync.ServerDecision
import app.velor.core.domain.finance.sync.SyncIds
import app.velor.core.domain.finance.sync.SyncSnapshot
import app.velor.core.domain.finance.sync.SyncState
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

/**
 * The local side of the synchronization, inside the database of the signed-in user, so the cursor and the state go
 * away with the account. Nothing here touches the network, and no call holds the database across one: read, call the
 * server, then write with the [owner] read at the start. Every write returns null or false, writing nothing, when the
 * open database is no longer the one of that [owner].
 */
interface SyncLocalStore {

    /** Whose database is open now; fails with [FinanceStorageUnavailableException] when there is none ready. */
    suspend fun owner(): StorageOwner

    /**
     * At most [limit] rows with a change not yet sent, deleted ones included, in dependency order. Rows with an id in
     * [skip] are left out and never count against the limit or hold back a later table.
     */
    suspend fun readPending(limit: Int, skip: Set<String> = emptySet()): PendingBatch

    /** How many rows have a change not yet sent; emits only while the storage is ready. */
    fun observePendingCount(): Flow<Int>

    /** The ids of the rows with a change not yet sent; emits only while the storage is ready. */
    fun observePendingIds(): Flow<PendingIds>

    /**
     * A stamp that rises with every local write that leaves a row pending, edits of a row that already was pending
     * included, and falls only when a mark is cleared or overwritten by the server. Emits only while the storage is
     * ready.
     */
    fun observePendingStamp(): Flow<Long>

    /**
     * In one write transaction, under the series exclusion: records the version the server gave each row, clears the
     * pending mark only of the rows that did not change since they were read, applies the deletions of
     * [SentRow.deletedAt] and saves [cursor] if the stored one is still [CursorAdvance.from]. Nothing is written when
     * any write fails. Returns how many marks were cleared, or null for a different [owner].
     */
    suspend fun confirmSent(owner: StorageOwner, rows: SentRows, cursor: CursorAdvance? = null): Int?

    /**
     * In one write transaction, under the series exclusion: reads the rows with the given [ids], calls [decide] (pure)
     * and writes what it returns exactly as given, without marking pending, together with its cursor. Nothing is
     * written when any write fails. Returns the result of [decide], or null, without reading or writing, for a
     * different [owner].
     */
    suspend fun <R> applyFromServer(owner: StorageOwner, ids: SyncIds, decide: (SyncSnapshot) -> ServerDecision<R>): R?

    suspend fun hasRecords(): Boolean

    suspend fun readState(): SyncState

    /** Emits only while the storage is ready. */
    fun observeState(): Flow<SyncState>

    /** Records a successful run at [at]; returns false for a different [owner]. */
    suspend fun recordSuccess(owner: StorageOwner, at: Instant): Boolean

    /** Records a failed attempt at [at] with a short [code] (no personal data); false for a different [owner]. */
    suspend fun recordFailure(owner: StorageOwner, at: Instant, code: String): Boolean
}
