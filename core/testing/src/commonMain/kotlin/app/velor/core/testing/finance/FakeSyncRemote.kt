package app.velor.core.testing.finance

import app.velor.core.domain.finance.sync.FieldProblem
import app.velor.core.domain.finance.sync.ServerPreference
import app.velor.core.domain.finance.sync.ServerRecord
import app.velor.core.domain.finance.sync.SyncChange
import app.velor.core.domain.finance.sync.SyncIgnoreReason
import app.velor.core.domain.finance.sync.SyncItemResult
import app.velor.core.domain.finance.sync.SyncItemStatus
import app.velor.core.domain.finance.sync.SyncPage
import app.velor.core.domain.finance.sync.SyncPush
import app.velor.core.domain.finance.sync.SyncPushResult
import app.velor.core.domain.finance.sync.SyncRemote
import app.velor.core.domain.finance.sync.SyncRemoteException
import app.velor.core.domain.finance.sync.SyncTable
import kotlin.time.Instant

/**
 * The server of one user, shared by every [FakeSyncRemote] (one per simulated device), with the rules of the real one:
 * the last write that arrives wins, a generated row only inserts, a live item over a deleted row is ignored unless its
 * base version is the one of the deletion, results come in the order of the batch and the same idempotency key with
 * the same batch returns the first answer. The answer of a push has a next cursor unless there is no pull cursor,
 * nothing was written, a row newer than the pull cursor and older than the first written one was not downloaded yet,
 * or an ignored item points to a version of this push. Rows come back exactly as they were sent.
 */
class FakeSyncServer {

    class Row(val table: SyncTable, val id: String, var value: Any, var deletedAt: Instant?, var version: Long)

    private val rows = linkedMapOf<Pair<SyncTable, String>, Row>()
    private val answers = HashMap<String, Pair<List<String>, SyncPushResult>>()
    private var versions = 0L
    var preference: ServerPreference? = null
        private set

    val invalidIds = mutableSetOf<String>()
    var applied = 0
        private set

    fun row(table: SyncTable, id: String) = rows[table to id]

    fun push(batch: SyncPush, key: String): SyncPushResult {
        val fingerprint = batch.categories.map { "c:${it.value}:${it.deletedAt}:${it.baseVersion}:${it.generated}" } +
            batch.tags.map { "g:${it.value}:${it.deletedAt}:${it.baseVersion}:${it.generated}" } +
            batch.accounts.map { "a:${it.value}:${it.deletedAt}:${it.baseVersion}:${it.generated}" } +
            batch.series.map { "s:${it.value}:${it.deletedAt}:${it.baseVersion}:${it.generated}" } +
            batch.transactions.map { "t:${it.value}:${it.deletedAt}:${it.baseVersion}:${it.generated}" } +
            listOf("p:${batch.preferences?.principalCurrency}:${batch.preferences?.updatedAt}", "k:${batch.pullCursor}")
        answers[key]?.let { (stored, answer) ->
            if (stored != fingerprint) throw SyncRemoteException.KeyReused()
            return answer
        }
        applied++
        val before = versions
        val results = batch.categories.map { item(SyncTable.CATEGORY, it.value.id, it) } +
            batch.tags.map { item(SyncTable.TAG, it.value.id, it) } +
            batch.accounts.map { item(SyncTable.ACCOUNT, it.value.id, it) } +
            batch.series.map { item(SyncTable.SERIES, it.value.id, it) } +
            batch.transactions.map { item(SyncTable.TRANSACTION, it.value.id, it) } +
            listOfNotNull(
                batch.preferences?.let {
                    preference = ServerPreference(it.principalCurrency, it.updatedAt, ++versions)
                    SyncItemResult(SyncTable.PREFERENCES, null, SyncItemStatus.ACCEPTED, versions)
                },
            )
        val answer = SyncPushResult(results, nextCursor(batch.pullCursor, before, results))
        answers[key] = fingerprint to answer
        return answer
    }

    private fun nextCursor(pullCursor: String?, before: Long, results: List<SyncItemResult>): String? {
        val pulled = pullCursor?.toLongOrNull() ?: return null
        val stored = rows.values.map { it.version } + listOfNotNull(preference?.version)
        val unseen = stored.any { it > pulled && it <= before }
        val ignoredHere = results.any { it.status == SyncItemStatus.IGNORED && (it.version ?: 0) > before }
        return versions.toString().takeIf { versions > before && pulled <= before && !unseen && !ignoredHere }
    }

    private fun item(table: SyncTable, id: String, change: SyncChange<Any>): SyncItemResult {
        val current = rows[table to id]
        return when {
            id in invalidIds -> SyncItemResult(
                table, id, SyncItemStatus.INVALID, null, problems = listOf(FieldProblem("name", "INVALID_VALUE")),
            )
            change.generated && current != null -> ignored(table, id, current, SyncIgnoreReason.ALREADY_EXISTS)
            current?.deletedAt != null && change.deletedAt == null && change.baseVersion != current.version ->
                ignored(table, id, current, SyncIgnoreReason.DELETED)
            current?.deletedAt != null && change.deletedAt != null ->
                SyncItemResult(table, id, SyncItemStatus.ACCEPTED, current.version)
            else -> {
                val row = current ?: Row(table, id, change.value, change.deletedAt, 0).also { rows[table to id] = it }
                row.value = change.value
                row.deletedAt = change.deletedAt
                row.version = ++versions
                SyncItemResult(table, id, SyncItemStatus.ACCEPTED, row.version)
            }
        }
    }

    private fun ignored(table: SyncTable, id: String, row: Row, reason: SyncIgnoreReason) =
        SyncItemResult(table, id, SyncItemStatus.IGNORED, row.version, reason)

    @Suppress("UNCHECKED_CAST")
    fun pull(cursor: String?, limit: Int): SyncPage {
        val after = cursor?.toLongOrNull() ?: 0L
        val entries: List<Pair<Long, Any>> = (rows.values.map { it.version to it as Any } +
            listOfNotNull(preference?.let { it.version to it as Any })).filter { it.first > after }.sortedBy { it.first }
        val taken = entries.take(limit)
        val last = taken.lastOrNull()?.first ?: after
        fun <T> typed(table: SyncTable) = taken
            .mapNotNull { (it.second as? Row)?.takeIf { row -> row.table == table } }
            .map { ServerRecord(it.value as T, it.deletedAt, it.version) }
        return SyncPage(
            categories = typed(SyncTable.CATEGORY),
            tags = typed(SyncTable.TAG),
            accounts = typed(SyncTable.ACCOUNT),
            series = typed(SyncTable.SERIES),
            transactions = typed(SyncTable.TRANSACTION),
            preferences = taken.firstNotNullOfOrNull { it.second as? ServerPreference },
            nextCursor = last.toString(),
            hasMore = entries.size > taken.size,
        )
    }
}

/** A device's connection to a [FakeSyncServer], with failures and hooks for the tests. */
class FakeSyncRemote(val server: FakeSyncServer = FakeSyncServer()) : SyncRemote {

    val pushes = mutableListOf<Pair<SyncPush, String>>()
    val pulls = mutableListOf<String?>()
    val failures = ArrayDeque<SyncRemoteException>()
    var pageSize = Int.MAX_VALUE
    var onPush: suspend () -> Unit = {}
    var onPull: suspend () -> Unit = {}

    /** The next push is applied by the server but the answer is lost, as in a network failure after the commit. */
    var loseNextAnswer = false

    override suspend fun push(batch: SyncPush, idempotencyKey: String): SyncPushResult {
        pushes += batch to idempotencyKey
        onPush()
        failures.removeFirstOrNull()?.let { throw it }
        val answer = server.push(batch, idempotencyKey)
        if (loseNextAnswer) {
            loseNextAnswer = false
            throw SyncRemoteException.Network()
        }
        return answer
    }

    override suspend fun pull(cursor: String?, limit: Int): SyncPage {
        pulls += cursor
        onPull()
        failures.removeFirstOrNull()?.let { throw it }
        return server.pull(cursor, minOf(limit, pageSize))
    }
}
