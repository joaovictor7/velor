package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.exchange.StorageOwner
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.FinanceStorageUnavailableException
import app.velor.core.domain.finance.repository.SyncLocalStore
import app.velor.core.domain.finance.sync.CursorAdvance
import app.velor.core.domain.finance.sync.FieldProblem
import app.velor.core.domain.finance.sync.MAX_BATCH_ITEMS
import app.velor.core.domain.finance.sync.PendingByType
import app.velor.core.domain.finance.sync.PlannedItem
import app.velor.core.domain.finance.sync.PrincipalCurrencySync
import app.velor.core.domain.finance.sync.SentRow
import app.velor.core.domain.finance.sync.SentRows
import app.velor.core.domain.finance.sync.SyncIgnoreReason
import app.velor.core.domain.finance.sync.SyncItemResult
import app.velor.core.domain.finance.sync.SyncItemStatus
import app.velor.core.domain.finance.sync.SyncPage
import app.velor.core.domain.finance.sync.SyncPlan
import app.velor.core.domain.finance.sync.SyncPushResult
import app.velor.core.domain.finance.sync.SyncRemote
import app.velor.core.domain.finance.sync.SyncRemoteException
import app.velor.core.domain.finance.sync.SyncTable
import app.velor.core.domain.finance.sync.ids
import app.velor.core.domain.finance.sync.joinServerPage
import app.velor.core.domain.finance.sync.merged
import app.velor.core.domain.finance.sync.planBatch
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** An item the server refused: which row and which fields, never the values. */
class RejectedItem(val table: SyncTable, val id: String?, val problems: List<FieldProblem>) {
    override fun toString() = "RejectedItem(table=$table, problems=${problems.map { it.field + ":" + it.code }})"
}

data class SyncPending(val total: Int, val unsendable: Int, val byType: PendingByType = PendingByType()) {
    val sendable get() = (total - unsendable).coerceAtLeast(0)
}

/** How a run of [SyncNowUseCase] ended. Only [Completed] means the device and the server were reconciled. */
sealed interface SyncOutcome {

    /** Everything sent and received; [rejected] rows stay pending and were not blocking the others. */
    class Completed(val rejected: List<RejectedItem>) : SyncOutcome

    data object Offline : SyncOutcome

    data object SessionInvalid : SyncOutcome

    /** Not an error: the account has to confirm the e-mail before synchronizing. */
    data object EmailNotVerified : SyncOutcome

    /** Not an error: this version of the app is too old to synchronize. */
    data object UpdateRequired : SyncOutcome

    class RateLimited(val retryAfter: Duration) : SyncOutcome

    data object ServerError : SyncOutcome

    data object StorageUnavailable : SyncOutcome

    /** The signed-in user changed during the run; nothing else was written. */
    data object OwnerChanged : SyncOutcome

    /** The run that this call joined was cancelled before finishing. */
    data object Interrupted : SyncOutcome
}

/**
 * "Sync now": sends every pending change, then pulls until the server has no more, then completes the monthly
 * occurrences. Without a stored cursor, a pull also runs before the first send, so the server can answer each send
 * with a cursor that skips what was just sent; when that run has nothing to send, it does not pull again. Only one run
 * happens at a time and a call made meanwhile joins the running one and returns its outcome.
 * Without internet ([isOnline] false) a call that would start a run returns [SyncOutcome.Offline] at once: nothing is
 * sent, [isRunning] never turns on and the sync state is not written.
 * The database is never held during a network call: the owner is read first and every write is refused when the
 * signed-in user is no longer that owner. Writes the state codes [CODE_NETWORK] and the like in the sync state, which
 * the screens turn into text; [CODE_EMAIL_NOT_VERIFIED] and [CODE_UPDATE_REQUIRED] are states, not failures.
 */
class SyncNowUseCase(
    private val store: SyncLocalStore,
    private val remote: SyncRemote,
    private val principalCurrency: PrincipalCurrencySync,
    private val clock: FinanceClock,
    private val ids: IdGenerator,
    private val isOnline: () -> Boolean,
    private val generation: StateFlow<Long> = MutableStateFlow(0L),
    private val completeOccurrences: suspend () -> Unit,
) {
    private val lock = Mutex()
    private var running: CompletableDeferred<SyncOutcome>? = null
    private var lastKey: LotKey? = null
    private var blocked: Blocked? = null
    private val unsendable = MutableStateFlow(0)
    private val _refusedIds = MutableStateFlow<Set<String>>(emptySet())
    private val _isRunning = MutableStateFlow(false)
    private val _finishedGeneration = MutableStateFlow<Long?>(null)
    private var unsendableOwner: StorageOwner? = null
    private val _newData = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private class LotKey(val fingerprint: List<String>, val key: String)

    private class Blocked(val owner: StorageOwner, val until: Instant)

    private class OwnerChangedSignal : RuntimeException()

    private class News(var arrived: Boolean = false)

    fun observePending(): Flow<SyncPending> = combine(
        store.observePendingCount(),
        store.observePendingIds(),
        unsendable,
        _refusedIds,
    ) { total, ids, blocked, refused ->
        SyncPending(
            total = total,
            unsendable = blocked.coerceIn(0, total),
            byType = PendingByType(
                entries = (ids.transactions - refused).size,
                accounts = (ids.accounts - refused).size,
                categories = (ids.categories - refused).size,
                tags = (ids.tags - refused).size,
            ),
        )
    }

    /** Ids of the rows the server refused as invalid in the last run; empty for each new user until a run. */
    val refusedIds: StateFlow<Set<String>> = _refusedIds.asStateFlow()

    /** True while a run is in progress, whoever started it. */
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    /** The newest [generation] of the database a call of [invoke] ended for; null before any call ends. */
    val finishedGeneration: StateFlow<Long?> = _finishedGeneration.asStateFlow()

    val newData: SharedFlow<Unit> = _newData.asSharedFlow()

    suspend operator fun invoke(): SyncOutcome {
        var started = generation.value
        return try {
            val answer = joinOrRun()
            val outcome = answer.outcome
            if (answer.joined && (outcome == SyncOutcome.OwnerChanged || outcome == SyncOutcome.Interrupted)) {
                started = generation.value
                joinOrRun().outcome
            } else {
                outcome
            }
        } finally {
            _finishedGeneration.update { maxOf(it ?: started, started) }
        }
    }

    private class Answer(val outcome: SyncOutcome, val joined: Boolean)

    private suspend fun joinOrRun(): Answer {
        val mine = CompletableDeferred<SyncOutcome>()
        var offline = false
        val joined = lock.withLock {
            running ?: run {
                if (isOnline()) {
                    running = mine
                    _isRunning.value = true
                } else {
                    offline = true
                }
                null
            }
        }
        if (joined != null) return Answer(joined.await(), joined = true)
        if (offline) return Answer(SyncOutcome.Offline, joined = false)
        val outcome = try {
            execute()
        } catch (error: CancellationException) {
            release(mine, SyncOutcome.Interrupted)
            throw error
        } catch (error: Throwable) {
            release(mine, SyncOutcome.Interrupted)
            throw error
        }
        release(mine, outcome)
        return Answer(outcome, joined = false)
    }

    private suspend fun release(mine: CompletableDeferred<SyncOutcome>, outcome: SyncOutcome) =
        withContext(NonCancellable) {
            lock.withLock {
                running = null
                _isRunning.value = false
            }
            mine.complete(outcome)
        }

    private suspend fun execute(): SyncOutcome {
        val owner = try {
            store.owner()
        } catch (error: FinanceStorageUnavailableException) {
            return SyncOutcome.StorageUnavailable
        }
        if (unsendableOwner != owner) {
            unsendableOwner = owner
            unsendable.value = 0
            _refusedIds.value = emptySet()
        }
        blocked?.takeIf { it.owner == owner }?.let { wait ->
            val left = wait.until - clock.now()
            if (left.isPositive()) return SyncOutcome.RateLimited(left)
        }
        return try {
            run(owner)
        } catch (error: OwnerChangedSignal) {
            SyncOutcome.OwnerChanged
        } catch (error: SyncRemoteException) {
            fail(owner, error)
        } catch (error: FinanceStorageUnavailableException) {
            SyncOutcome.StorageUnavailable
        }
    }

    private suspend fun run(owner: StorageOwner): SyncOutcome {
        val rejected = mutableListOf<RejectedItem>()
        val hadRecords = store.hasRecords()
        val news = News()
        try {
            val firstDownload = store.readState().cursor == null
            if (firstDownload) pullAll(owner, news)
            val sent = pushAll(owner, rejected, news)
            if (sent || !firstDownload) pullAll(owner, news)
            try {
                completeOccurrences()
            } catch (error: CancellationException) {
                throw error
            } catch (error: Exception) {
                if (error is FinanceStorageUnavailableException) return SyncOutcome.StorageUnavailable
            }
            val recorded = if (rejected.isEmpty()) {
                store.recordSuccess(owner, clock.now())
            } else {
                store.recordFailure(owner, clock.now(), CODE_INVALID_ITEMS)
            }
            return if (recorded) SyncOutcome.Completed(rejected) else SyncOutcome.OwnerChanged
        } finally {
            if (hadRecords && news.arrived) announceNewData(owner)
        }
    }

    private suspend fun announceNewData(owner: StorageOwner) = withContext(NonCancellable) {
        val current = try {
            store.owner()
        } catch (error: FinanceStorageUnavailableException) {
            null
        }
        if (current == owner) _newData.tryEmit(Unit)
    }

    private suspend fun pushAll(owner: StorageOwner, rejected: MutableList<RejectedItem>, news: News): Boolean {
        var sent = false
        val skip = mutableSetOf<String>()
        var preferenceDone = false
        repeat(MAX_LOTS) {
            val preference = if (preferenceDone) null else principalCurrency.readPending()
            val batch = store.readPending(MAX_BATCH_ITEMS - (if (preference == null) 0 else 1), skip)
            if (batch.size == 0 && preference == null) {
                unsendable.value = skip.size
                _refusedIds.value = skip.toSet()
                return sent
            }
            val cursor = store.readState().cursor
            ensureOwner(owner)
            val plan = planBatch(batch, preference, cursor)
            val answer = send(plan)
            sent = true
            val results = answer.results
            val confirmation = settle(plan, results, rejected, skip)
            unsendable.value = skip.size
            _refusedIds.value = skip.toSet()
            val advance = cursor?.let { from -> answer.nextCursor?.let { CursorAdvance(from, it) } }
            store.confirmSent(owner, confirmation.rows, advance) ?: throw OwnerChangedSignal()
            if (confirmation.deletedElsewhere) news.arrived = true
            if (preference != null) {
                preferenceDone = true
                if (!confirmation.preferenceInvalid) {
                    principalCurrency.confirmSent(owner, preference, confirmation.preferenceVersion)
                        ?: throw OwnerChangedSignal()
                }
            }
        }
        return sent
    }

    private suspend fun ensureOwner(owner: StorageOwner) {
        if (store.owner() != owner) throw OwnerChangedSignal()
    }

    private suspend fun send(plan: SyncPlan): SyncPushResult {
        val fingerprint = listOf("cursor:${plan.push.pullCursor}") +
            plan.items.map { "${it.table}:${it.id}:${it.pendingChange}" }
        val reused = lastKey?.takeIf { it.fingerprint == fingerprint }?.key
        val key = reused ?: ids.newId()
        lastKey = LotKey(fingerprint, key)
        val answer = try {
            remote.push(plan.push, key)
        } catch (error: SyncRemoteException.KeyReused) {
            val fresh = ids.newId()
            lastKey = LotKey(fingerprint, fresh)
            remote.push(plan.push, fresh)
        }
        lastKey = null
        val results = answer.results
        if (results.size != plan.items.size || results.indices.any { !results[it].matches(plan.items[it]) }) {
            throw SyncRemoteException.ServerFailure("Push answer does not match the batch")
        }
        return answer
    }

    private fun SyncItemResult.matches(item: PlannedItem) = table == item.table && id == item.id

    private class Confirmation(
        val rows: SentRows,
        val preferenceVersion: Long?,
        val preferenceInvalid: Boolean,
        val deletedElsewhere: Boolean,
    )

    private fun settle(
        plan: SyncPlan,
        results: List<SyncItemResult>,
        rejected: MutableList<RejectedItem>,
        skip: MutableSet<String>,
    ): Confirmation {
        val rows = mapOf(
            SyncTable.CATEGORY to mutableListOf<SentRow>(),
            SyncTable.TAG to mutableListOf(),
            SyncTable.ACCOUNT to mutableListOf(),
            SyncTable.SERIES to mutableListOf(),
            SyncTable.TRANSACTION to mutableListOf(),
        )
        val now = clock.now()
        var preferenceVersion: Long? = null
        var preferenceInvalid = false
        var deletedElsewhere = false
        plan.items.forEachIndexed { index, item ->
            val result = results[index]
            when (result.status) {
                SyncItemStatus.INVALID -> {
                    rejected += RejectedItem(item.table, item.id, result.problems)
                    if (item.id == null) preferenceInvalid = true else skip += item.id
                }
                SyncItemStatus.ACCEPTED -> {
                    if (item.id == null) {
                        preferenceVersion = result.version
                    } else {
                        rows.getValue(item.table) += SentRow(item.id, item.pendingChange, result.version ?: 0)
                    }
                }
                SyncItemStatus.IGNORED -> {
                    if (item.id != null) rows.getValue(item.table) += ignoredRow(item, item.id, result, now)
                    if (result.reason == SyncIgnoreReason.DELETED) deletedElsewhere = true
                }
            }
        }
        val sentRows = SentRows(
            categories = rows.getValue(SyncTable.CATEGORY),
            accounts = rows.getValue(SyncTable.ACCOUNT),
            series = rows.getValue(SyncTable.SERIES),
            transactions = rows.getValue(SyncTable.TRANSACTION),
            tags = rows.getValue(SyncTable.TAG),
        )
        return Confirmation(sentRows, preferenceVersion, preferenceInvalid, deletedElsewhere)
    }

    private fun ignoredRow(item: PlannedItem, id: String, result: SyncItemResult, now: Instant) =
        if (result.reason == SyncIgnoreReason.DELETED) {
            SentRow(id, item.pendingChange, result.version ?: 0, deletedAt = now)
        } else {
            SentRow(id, item.pendingChange, 0)
        }

    private suspend fun pullAll(owner: StorageOwner, news: News) {
        var cursor = store.readState().cursor
        val released = finishedGeneration.value == generation.value
        val atOnce = cursor != null || released || store.hasRecords()
        val held = mutableListOf<SyncPage>()
        while (true) {
            val page = remote.pull(cursor, PULL_LIMIT)
            if (atOnce) held += page else apply(owner, page, news)
            if (!page.hasMore) break
            if (page.nextCursor == cursor) throw SyncRemoteException.ServerFailure("Pull cursor did not advance")
            cursor = page.nextCursor
        }
        if (atOnce) apply(owner, held.merged(), news)
    }

    private suspend fun apply(owner: StorageOwner, page: SyncPage, news: News) {
        page.preferences?.let { principalCurrency.applyFromServer(owner, it) ?: throw OwnerChangedSignal() }
        val brought = store.applyFromServer(owner, page.ids()) { snapshot -> joinServerPage(snapshot, page) }
            ?: throw OwnerChangedSignal()
        if (brought) news.arrived = true
    }

    private suspend fun fail(owner: StorageOwner, error: SyncRemoteException): SyncOutcome {
        val (outcome, code) = when (error) {
            is SyncRemoteException.Network -> SyncOutcome.Offline to CODE_NETWORK
            is SyncRemoteException.InvalidSession -> SyncOutcome.SessionInvalid to CODE_SESSION
            is SyncRemoteException.EmailNotVerified -> SyncOutcome.EmailNotVerified to CODE_EMAIL_NOT_VERIFIED
            is SyncRemoteException.UpdateRequired -> SyncOutcome.UpdateRequired to CODE_UPDATE_REQUIRED
            is SyncRemoteException.TooManyRequests -> {
                val wait = error.retryAfter ?: DEFAULT_RATE_LIMIT_WAIT
                blocked = Blocked(owner, clock.now() + wait)
                SyncOutcome.RateLimited(wait) to CODE_RATE_LIMITED
            }
            is SyncRemoteException.KeyReused, is SyncRemoteException.ServerFailure ->
                SyncOutcome.ServerError to CODE_SERVER
        }
        try {
            store.recordFailure(owner, clock.now(), code)
        } catch (storage: FinanceStorageUnavailableException) {
            return SyncOutcome.StorageUnavailable
        }
        return outcome
    }

    companion object {
        const val CODE_NETWORK = "NETWORK"
        const val CODE_SESSION = "SESSION"
        const val CODE_EMAIL_NOT_VERIFIED = "EMAIL_NOT_VERIFIED"
        const val CODE_UPDATE_REQUIRED = "UPDATE_REQUIRED"
        const val CODE_RATE_LIMITED = "RATE_LIMITED"
        const val CODE_SERVER = "SERVER"
        const val CODE_INVALID_ITEMS = "INVALID_ITEMS"

        private const val PULL_LIMIT = 3000
        private const val MAX_LOTS = 200
        private val DEFAULT_RATE_LIMIT_WAIT = 60.seconds
    }
}
