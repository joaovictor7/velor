package app.velor.core.domain.finance.sync

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionSeries
import kotlin.time.Duration
import kotlin.time.Instant

enum class SyncTable { CATEGORY, ACCOUNT, SERIES, TRANSACTION, PREFERENCES }

/**
 * A row to send. [baseVersion] is the last version of the row this device saw (null when it never was synced) and
 * [generated] tells that the app created the row, nobody edited it since and it was never synced. Never prints its
 * content.
 */
class SyncChange<out T>(val value: T, val deletedAt: Instant?, val baseVersion: Long?, val generated: Boolean) {
    override fun toString() = "SyncChange(baseVersion=$baseVersion, deleted=${deletedAt != null}, generated=$generated)"
}

class PreferenceChange(val principalCurrency: String, val updatedAt: Instant, val baseVersion: Long?) {
    override fun toString() = "PreferenceChange(baseVersion=$baseVersion)"
}

/** One lot, in the order the server applies it: categories, accounts, series, transactions, then preferences. */
class SyncPush(
    val categories: List<SyncChange<Category>> = emptyList(),
    val accounts: List<SyncChange<FinancialAccount>> = emptyList(),
    val series: List<SyncChange<TransactionSeries>> = emptyList(),
    val transactions: List<SyncChange<FinancialTransaction>> = emptyList(),
    val preferences: PreferenceChange? = null,
    val pullCursor: String? = null,
) {
    val size get() =
        categories.size + accounts.size + series.size + transactions.size + (if (preferences == null) 0 else 1)

    override fun toString() = "SyncPush(size=$size)"
}

enum class SyncItemStatus { ACCEPTED, IGNORED, INVALID }

enum class SyncIgnoreReason { ALREADY_EXISTS, DELETED, OTHER }

class FieldProblem(val field: String, val code: String)

/**
 * The server verdict on one sent item. [id] is null only for preferences, [version] is the one the server keeps for
 * the row (null when [status] is [SyncItemStatus.INVALID]) and [reason] is set only when ignored.
 */
class SyncItemResult(
    val table: SyncTable,
    val id: String?,
    val status: SyncItemStatus,
    val version: Long?,
    val reason: SyncIgnoreReason? = null,
    val problems: List<FieldProblem> = emptyList(),
)

/**
 * One result per sent item. [nextCursor] points past the versions this push wrote, so they are not pulled back; null
 * keeps the stored cursor.
 */
class SyncPushResult(val results: List<SyncItemResult>, val nextCursor: String? = null)

class ServerPreference(val principalCurrency: String, val updatedAt: Instant, val version: Long) {
    override fun toString() = "ServerPreference(version=$version)"
}

/** One page of the pull, deleted rows included; [hasMore] says that [nextCursor] leads to more. */
class SyncPage(
    val categories: List<ServerRecord<Category>> = emptyList(),
    val accounts: List<ServerRecord<FinancialAccount>> = emptyList(),
    val series: List<ServerRecord<TransactionSeries>> = emptyList(),
    val transactions: List<ServerRecord<FinancialTransaction>> = emptyList(),
    val preferences: ServerPreference? = null,
    val nextCursor: String,
    val hasMore: Boolean,
) {
    val size get() = categories.size + accounts.size + series.size + transactions.size

    override fun toString() = "SyncPage(size=$size, hasMore=$hasMore)"
}

/**
 * The server side of the synchronization. Models here are the domain ones; the mapping to the wire contract lives in
 * the implementation. Failures are [SyncRemoteException]; a call never partially succeeds.
 */
interface SyncRemote {

    /**
     * Sends [batch] under [idempotencyKey]: repeating the same key with the same batch returns the answer of the first
     * time without applying it again. Returns one result per item, in the order of [SyncPush].
     */
    suspend fun push(batch: SyncPush, idempotencyKey: String): SyncPushResult

    /** Changes after [cursor] (null for the start), at most [limit] of them. */
    suspend fun pull(cursor: String?, limit: Int): SyncPage
}

sealed class SyncRemoteException(message: String) : RuntimeException(message) {
    class Network : SyncRemoteException("Network failure")

    /** The server answered 401: expired, revoked session or deleted account; the session layer decides the cleanup. */
    class InvalidSession : SyncRemoteException("Session no longer valid")

    class EmailNotVerified : SyncRemoteException("E-mail not verified")

    class UpdateRequired : SyncRemoteException("App update required")

    class TooManyRequests(val retryAfter: Duration?) : SyncRemoteException("Too many requests")

    class KeyReused : SyncRemoteException("Idempotency key reused with another batch")

    class ServerFailure(message: String = "Server failure") : SyncRemoteException(message)
}
