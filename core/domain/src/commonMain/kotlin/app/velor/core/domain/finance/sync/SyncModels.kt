package app.velor.core.domain.finance.sync

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionSeries
import kotlin.time.Instant

/**
 * A stored row with what synchronization needs: [deletedAt] (null for a live row), the [version] the server gave it (0
 * while never sent) and [pendingChange], the local change counter (0 when the row matches the server, above 0 when it
 * has a change not yet sent). Never prints its content.
 */
class SyncRecord<out T>(val value: T, val deletedAt: Instant?, val version: Long, val pendingChange: Long) {
    val isPending get() = pendingChange > 0

    override fun toString() = "SyncRecord(version=$version, pending=$isPending, deleted=${deletedAt != null})"
}

/**
 * The rows with a change not yet sent, in dependency order: when a table has rows here, every table before it
 * (categories, accounts, series, transactions) has no pending row left outside this batch. [unreadRecords] counts the
 * pending rows that could not be read and are left out. Never prints its content.
 */
class PendingBatch(
    val categories: List<SyncRecord<Category>>,
    val accounts: List<SyncRecord<FinancialAccount>>,
    val series: List<SyncRecord<TransactionSeries>>,
    val transactions: List<SyncRecord<FinancialTransaction>>,
    val unreadRecords: Int = 0,
) {
    val size get() = categories.size + accounts.size + series.size + transactions.size

    override fun toString() =
        "PendingBatch(categories=${categories.size}, accounts=${accounts.size}, series=${series.size}, " +
            "transactions=${transactions.size})"
}

/** The ids of the rows with a change not yet sent, deleted and unreadable ones included. */
class PendingIds(
    val categories: Set<String> = emptySet(),
    val accounts: Set<String> = emptySet(),
    val transactions: Set<String> = emptySet(),
) {
    override fun toString() =
        "PendingIds(categories=${categories.size}, accounts=${accounts.size}, transactions=${transactions.size})"
}

/** How many entries, accounts and categories wait to be sent; preferences and series are not counted here. */
data class PendingByType(val entries: Int = 0, val accounts: Int = 0, val categories: Int = 0)

/**
 * A sent row the server answered: [pendingChange] is the one the row had when it was read for sending. [deletedAt] is
 * set only when the server ignored the row because it is deleted there: the deletion is applied to the row, together
 * with [version], if it did not change meanwhile, and otherwise nothing of it changes.
 */
class SentRow(val id: String, val pendingChange: Long, val version: Long, val deletedAt: Instant? = null) {
    override fun toString() = "SentRow(version=$version)"
}

class SentRows(
    val categories: List<SentRow> = emptyList(),
    val accounts: List<SentRow> = emptyList(),
    val series: List<SentRow> = emptyList(),
    val transactions: List<SentRow> = emptyList(),
)

/** The cursor [to] that a push answered with, valid only while the stored one is still the [from] it sent. */
class CursorAdvance(val from: String, val to: String)

/** The ids of the rows a server page touches. */
class SyncIds(
    val categories: Set<String> = emptySet(),
    val accounts: Set<String> = emptySet(),
    val series: Set<String> = emptySet(),
    val transactions: Set<String> = emptySet(),
)

/**
 * The local rows with the requested ids, deleted ones included, read in the transaction that applies a server batch.
 * [unreadIds] are requested ids whose row exists but could not be read: they must not be overwritten.
 */
class SyncSnapshot(
    val categories: List<SyncRecord<Category>>,
    val accounts: List<SyncRecord<FinancialAccount>>,
    val series: List<SyncRecord<TransactionSeries>>,
    val transactions: List<SyncRecord<FinancialTransaction>>,
    val unreadRecords: Int = 0,
    val unreadIds: Set<String> = emptySet(),
) {
    override fun toString() =
        "SyncSnapshot(categories=${categories.size}, accounts=${accounts.size}, series=${series.size}, " +
            "transactions=${transactions.size})"
}

/**
 * A row exactly as the server sent it. [rawKind] is the stored value of the row's type column (flow, kind or type)
 * when this app does not know it: [value] then carries a placeholder there and the row is written with [rawKind], which
 * makes it an unreadable row. Never prints its content.
 */
class ServerRecord<out T>(val value: T, val deletedAt: Instant?, val version: Long, val rawKind: String? = null) {
    override fun toString() = "ServerRecord(version=$version, deleted=${deletedAt != null})"
}

/** What one server batch writes; [cursor], when not null, is saved in the same transaction. */
class ServerWrites(
    val categories: List<ServerRecord<Category>> = emptyList(),
    val accounts: List<ServerRecord<FinancialAccount>> = emptyList(),
    val series: List<ServerRecord<TransactionSeries>> = emptyList(),
    val transactions: List<ServerRecord<FinancialTransaction>> = emptyList(),
    val cursor: String? = null,
) {
    override fun toString() =
        "ServerWrites(categories=${categories.size}, accounts=${accounts.size}, series=${series.size}, " +
            "transactions=${transactions.size})"
}

class ServerDecision<out R>(val writes: ServerWrites, val result: R)

/**
 * [lastErrorCode] is a short code with no personal data, null after a success. [schemaVersion] is the local database
 * version that last wrote the state.
 */
data class SyncState(
    val cursor: String? = null,
    val lastSuccessAt: Instant? = null,
    val lastAttemptAt: Instant? = null,
    val lastErrorCode: String? = null,
    val schemaVersion: Int = 0,
)
