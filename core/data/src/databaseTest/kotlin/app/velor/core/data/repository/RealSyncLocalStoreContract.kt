package app.velor.core.data.repository

import androidx.room3.useWriterConnection
import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.data.database.UserDatabaseFailure
import app.velor.core.data.database.UserDatabaseFailureReporter
import app.velor.core.data.database.UserDatabaseGateway
import app.velor.core.data.database.UserDatabaseOpen
import app.velor.core.data.database.UserDatabaseProvider
import app.velor.core.data.database.UserDatabaseState
import app.velor.core.data.database.toOpen
import app.velor.core.data.database.use
import app.velor.core.database.DatabaseOpenResult
import app.velor.core.database.VelorDatabase
import app.velor.core.database.entity.AccountEntity
import app.velor.core.database.entity.CategoryEntity
import app.velor.core.database.entity.TransactionEntity
import app.velor.core.database.entity.TransactionSeriesEntity
import app.velor.core.domain.finance.sync.CursorAdvance
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.repository.SyncLocalStore
import app.velor.core.domain.finance.sync.SentRow
import app.velor.core.domain.finance.sync.SentRows
import app.velor.core.domain.finance.sync.ServerDecision
import app.velor.core.domain.finance.sync.ServerRecord
import app.velor.core.domain.finance.sync.ServerWrites
import app.velor.core.domain.finance.sync.SyncIds
import app.velor.core.domain.finance.sync.SyncSnapshot
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.AuthUser
import app.velor.core.domain.repository.AuthRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

abstract class RealSyncLocalStoreContract {

    abstract suspend fun open(userId: String): DatabaseOpenResult

    abstract fun discard(userId: String)

    private val users = mutableListOf<String>()
    private val providers = mutableListOf<UserDatabaseProvider<VelorDatabase>>()

    private val gateway = object : UserDatabaseGateway<VelorDatabase> {
        override suspend fun open(userId: String): UserDatabaseOpen<VelorDatabase> =
            this@RealSyncLocalStoreContract.open(userId).toOpen()

        override suspend fun preserveUnreadable(userId: String) = Unit

        override suspend fun delete(userId: String) = Unit

        override fun close(database: VelorDatabase) = database.close()
    }

    private val dispatchers = object : DispatcherProvider {
        override val io: CoroutineDispatcher = Dispatchers.Default
        override val main: CoroutineDispatcher = Dispatchers.Default
        override val default: CoroutineDispatcher = Dispatchers.Default
    }

    private class Auth(initial: AuthState) : AuthRepository {
        override val authState = MutableStateFlow(initial)

        override suspend fun signIn(email: String, password: String) = Unit
        override suspend fun signInWithGoogle(idToken: String, nonce: String) = Unit

        override suspend fun signUp(displayName: String, email: String, password: String) = Unit

        override suspend fun resendVerification() = Unit

        override suspend fun refreshEmailVerified() = true

        override suspend fun sendPasswordReset(email: String) = Unit

        override suspend fun signOut() = Unit

        override suspend fun invalidateSession() = Unit
    }

    private object NoReport : UserDatabaseFailureReporter {
        override suspend fun report(failure: UserDatabaseFailure, cause: Throwable) = Unit
    }

    private inner class Device(userId: String) {
        val auth = Auth(signedIn(userId))
        val provider = UserDatabaseProvider(dispatchers, auth, gateway, NoReport)
        val series = TransactionSeriesRepositoryImpl(provider)
        val store: SyncLocalStore = SyncLocalStoreImpl(provider, series)
    }

    private fun signedIn(userId: String) = AuthState.SignedIn(AuthUser(userId, null, null, true, emptyList()))

    private suspend fun device(): Device {
        val id = "sync-store-${Clock.System.now().toEpochMilliseconds()}-${users.size}"
        users += id
        return Device(id).also {
            providers += it.provider
            it.provider.state.first { state -> state is UserDatabaseState.Ready }
        }
    }

    private suspend fun finish() {
        providers.forEach { it.close() }
        providers.clear()
        users.forEach { discard(it) }
        users.clear()
    }

    private fun accountEntity(id: String) = AccountEntity(
        id = id, name = "Account $id", sigla = "AC", kind = "CHECKING", currency = "BRL", openingBalanceCents = 0,
        openingDate = "2026-01-01", includeInTotal = true, settleInstallmentsFrom = null, archivedAt = null,
        createdAt = 1, updatedAt = 1,
    )

    private fun categoryEntity(id: String) = CategoryEntity(
        id = id, name = "Category $id", sigla = "CA", flow = "EXPENSE", systemKey = null, createdAt = 1, updatedAt = 1,
    )

    private fun seriesEntity(id: String) = TransactionSeriesEntity(
        id = id, kind = "MONTHLY", description = "Series $id", accountId = "a1", categoryId = "c1",
        excludedFromTotals = false, amountCents = -100, currency = "BRL", installments = null,
        startDate = "2026-01-10", endDate = null, dayOfMonth = 10, createdAt = 1, updatedAt = 1,
    )

    private fun transactionEntity(id: String) = TransactionEntity(
        id = id, type = "EXPENSE", amountCents = -100, date = "2026-01-10", accountId = "a1", counterAccountId = null,
        categoryId = "c1", currency = "BRL", description = "Transaction $id", excludedFromTotals = false,
        seriesId = null, installmentNumber = null, occurrenceMonth = null, autoSettle = true, createdAt = 1,
        updatedAt = 1,
    )

    private fun account(id: String) = FinancialAccount(
        id = id, name = "From the server", sigla = "SV", kind = AccountKind.CHECKING, openingBalanceCents = 0,
        openingDate = LocalDate(2026, 1, 1), createdAt = Instant.fromEpochMilliseconds(5),
        updatedAt = Instant.fromEpochMilliseconds(6),
    )

    private fun serverBatch(id: String, cursor: String): (SyncSnapshot) -> ServerDecision<String> = {
        val written = listOf(ServerRecord(account(id), deletedAt = null, version = 30))
        ServerDecision(ServerWrites(accounts = written, cursor = cursor), result = id)
    }

    private fun realTime(block: suspend CoroutineScope.() -> Unit) = runTest(timeout = 2.minutes) {
        withContext(Dispatchers.Default, block)
    }

    @Test
    fun pendingRowsAreReadMappedAndConfirmedThroughTheStore() = realTime {
        try {
            val device = device()
            device.provider.use { db ->
                db.categoryDao().upsert(categoryEntity("c1"))
                db.accountDao().upsert(accountEntity("a1"))
                db.accountDao().upsert(accountEntity("a2"))
                db.accountDao().softDelete("a2", deletedAt = 9_000)
            }

            val batch = device.store.readPending(limit = 10)
            assertEquals(listOf("c1"), batch.categories.map { it.value.id })
            assertEquals(listOf("a1", "a2"), batch.accounts.map { it.value.id })
            assertEquals(Instant.fromEpochMilliseconds(9_000), batch.accounts.last().deletedAt)
            assertTrue(batch.accounts.all { it.isPending && it.version == 0L })
            assertEquals(0, batch.unreadRecords)
            assertEquals(listOf("c1", "a1"), device.store.readPending(limit = 2).let { pending ->
                pending.categories.map { it.value.id } + pending.accounts.map { it.value.id }
            })

            val owner = device.store.owner()
            val cleared = device.store.confirmSent(
                owner,
                SentRows(
                    categories = batch.categories.map { SentRow(it.value.id, it.pendingChange, 21) },
                    accounts = batch.accounts.map { SentRow(it.value.id, it.pendingChange, 22) },
                ),
            )
            assertEquals(3, cleared)
            assertEquals(0, device.store.readPending(limit = 10).size)
        } finally {
            finish()
        }
    }

    @Test
    fun pendingCountFollowsWritesAndConfirmations() = realTime {
        try {
            val device = device()
            val count = device.store.observePendingCount()
            assertEquals(0, withTimeout(WAIT_MS) { count.first() })
            device.provider.use { db ->
                db.categoryDao().upsert(categoryEntity("c1"))
                db.accountDao().upsert(accountEntity("a1"))
            }
            assertEquals(2, withTimeout(WAIT_MS) { count.first { it == 2 } })

            val batch = device.store.readPending(limit = 10)
            device.store.confirmSent(
                device.store.owner(),
                SentRows(accounts = batch.accounts.map { SentRow(it.value.id, it.pendingChange, 3) }),
            )
            assertEquals(1, withTimeout(WAIT_MS) { count.first { it == 1 } })
        } finally {
            finish()
        }
    }

    @Test
    fun serverBatchIsAppliedForTheOwnerAndSavesTheCursorWithoutMarkingPending() = realTime {
        try {
            val device = device()
            val owner = device.store.owner()
            val result = device.store.applyFromServer(owner, SyncIds(), serverBatch("a-server", "cursor-1"))

            assertEquals("a-server", result)
            val stored = device.provider.use { db -> db.accountDao().find("a-server") }
            assertEquals(30L, stored?.version)
            assertEquals(0L, stored?.pendingSeq)
            assertEquals(0, device.store.readPending(limit = 10).size)
            assertEquals("cursor-1", device.store.readState().cursor)
            assertEquals("cursor-1", device.store.observeState().first().cursor)
        } finally {
            finish()
        }
    }

    @Test
    fun theCursorOfAPushIsSavedOnlyOverTheOneThatWasSent() = realTime {
        try {
            val device = device()
            val owner = device.store.owner()
            device.store.applyFromServer(owner, SyncIds(), serverBatch("a-server", "cursor-1"))

            device.store.confirmSent(owner, SentRows(), CursorAdvance("cursor-0", "cursor-9"))
            assertEquals("cursor-1", device.store.readState().cursor)

            device.store.confirmSent(owner, SentRows(), CursorAdvance("cursor-1", "cursor-2"))
            assertEquals("cursor-2", device.store.readState().cursor)
        } finally {
            finish()
        }
    }

    @Test
    fun anIgnoredDeletionIsAppliedOnlyToARowThatDidNotChange() = realTime {
        try {
            val device = device()
            device.provider.use { db ->
                listOf("1", "2").forEach {
                    db.categoryDao().upsert(categoryEntity("c$it"))
                    db.accountDao().upsert(accountEntity("a$it"))
                    db.transactionSeriesDao().upsert(seriesEntity("s$it"))
                    db.transactionDao().upsert(transactionEntity("t$it"))
                }
            }
            val read = device.store.readPending(limit = 10)
            device.provider.use { db ->
                db.categoryDao().upsert(categoryEntity("c2").copy(name = "Edited"))
                db.accountDao().upsert(accountEntity("a2").copy(name = "Edited"))
                db.transactionSeriesDao().upsert(seriesEntity("s2").copy(description = "Edited"))
                db.transactionDao().upsert(transactionEntity("t2").copy(description = "Edited"))
            }
            val at = Instant.fromEpochMilliseconds(9_000)
            fun sent(id: String, seen: Long) = SentRow(id, seen, 40, deletedAt = at)

            val cleared = device.store.confirmSent(
                device.store.owner(),
                SentRows(
                    categories = read.categories.map { sent(it.value.id, it.pendingChange) },
                    accounts = read.accounts.map { sent(it.value.id, it.pendingChange) },
                    series = read.series.map { sent(it.value.id, it.pendingChange) },
                    transactions = read.transactions.map { sent(it.value.id, it.pendingChange) },
                ),
            )

            assertEquals(4, cleared)
            device.provider.use { db ->
                val applied = listOf(
                    db.categoryDao().find("c1")?.let { listOf(it.deletedAt, it.version, it.pendingSeq, it.updatedAt) },
                    db.accountDao().find("a1")?.let { listOf(it.deletedAt, it.version, it.pendingSeq, it.updatedAt) },
                    db.transactionSeriesDao().find("s1")
                        ?.let { listOf(it.deletedAt, it.version, it.pendingSeq, it.updatedAt) },
                    db.transactionDao().find("t1")
                        ?.let { listOf(it.deletedAt, it.version, it.pendingSeq, it.updatedAt) },
                )
                assertEquals(List(4) { listOf<Long?>(9_000, 40, 0, 1) }, applied)
                val changed = listOf(
                    db.categoryDao().find("c2")?.let { listOf(it.deletedAt, it.version, it.pendingSeq) },
                    db.accountDao().find("a2")?.let { listOf(it.deletedAt, it.version, it.pendingSeq) },
                    db.transactionSeriesDao().find("s2")?.let { listOf(it.deletedAt, it.version, it.pendingSeq) },
                    db.transactionDao().find("t2")?.let { listOf(it.deletedAt, it.version, it.pendingSeq) },
                )
                assertEquals(List(4) { listOf<Long?>(null, 0, 2) }, changed)
            }
        } finally {
            finish()
        }
    }

    @Test
    fun aFailedConfirmationKeepsTheCursorAndTheRows() = realTime {
        try {
            val device = device()
            val owner = device.store.owner()
            device.store.applyFromServer(owner, SyncIds(), serverBatch("a-server", "cursor-1"))
            device.provider.use { db ->
                db.accountDao().upsert(accountEntity("a1"))
                db.accountDao().upsert(accountEntity("boom"))
                db.useWriterConnection { connection ->
                    connection.usePrepared(
                        "CREATE TRIGGER reject_confirm_boom BEFORE UPDATE ON accounts WHEN NEW.id = 'boom' " +
                            "BEGIN SELECT RAISE(ABORT, 'boom'); END",
                    ) { it.step() }
                }
            }
            val sent = device.store.readPending(limit = 10).accounts
                .map { SentRow(it.value.id, it.pendingChange, 41) }

            val failed = runCatching {
                device.store.confirmSent(owner, SentRows(accounts = sent), CursorAdvance("cursor-1", "cursor-2"))
            }.isFailure

            assertTrue(failed)
            assertEquals("cursor-1", device.store.readState().cursor)
            assertEquals(2, device.store.readPending(limit = 10).size)
        } finally {
            finish()
        }
    }

    @Test
    fun serverBatchWaitsForTheSeriesExclusion() = realTime {
        try {
            val device = device()
            val owner = device.store.owner()
            val applied = CompletableDeferred<String?>()
            device.series.exclusively {
                launch(Dispatchers.Default) {
                    val batch = serverBatch("a-waiting", "cursor-w")
                    applied.complete(device.store.applyFromServer(owner, SyncIds(), batch))
                }
                delay(HOLD_MS)
                assertFalse(applied.isCompleted)
            }
            assertEquals("a-waiting", withTimeout(WAIT_MS) { applied.await() })
            assertEquals("cursor-w", device.store.readState().cursor)
        } finally {
            finish()
        }
    }

    @Test
    fun everyWriteForAnotherOwnerIsRefusedAndWritesNothing() = realTime {
        try {
            val device = device()
            val first = device.store.owner()
            device.provider.use { db -> db.accountDao().upsert(accountEntity("a1")) }
            val sent = device.store.readPending(limit = 10).accounts.map { SentRow(it.value.id, it.pendingChange, 9) }

            val other = "sync-store-other-${Clock.System.now().toEpochMilliseconds()}"
            users += other
            device.auth.authState.value = signedIn(other)
            device.provider.state.first { it is UserDatabaseState.Ready && it.userId == other }
            device.provider.use { db -> db.accountDao().upsert(accountEntity("a-of-the-other")) }

            assertNull(device.store.applyFromServer(first, SyncIds(), serverBatch("a-server", "cursor-x")))
            assertNull(device.store.confirmSent(first, SentRows(accounts = sent)))
            assertFalse(device.store.recordSuccess(first, Instant.fromEpochMilliseconds(10)))
            assertFalse(device.store.recordFailure(first, Instant.fromEpochMilliseconds(11), "NETWORK"))

            device.provider.use { db ->
                assertNull(db.accountDao().find("a-server"))
                assertNull(db.accountDao().find("a1"))
                assertEquals(1L, db.accountDao().find("a-of-the-other")?.pendingSeq)
                assertNull(db.syncStateDao().find())
            }
            assertEquals(listOf("a-of-the-other"), device.store.readPending(limit = 10).accounts.map { it.value.id })
            assertEquals(null, device.store.readState().cursor)
        } finally {
            finish()
        }
    }

    @Test
    fun stateIsRecordedForTheOwnerAndTheErrorCodeIsKeptShort() = realTime {
        try {
            val device = device()
            val owner = device.store.owner()
            assertEquals(null, device.store.readState().lastSuccessAt)
            assertTrue(device.store.recordFailure(owner, Instant.fromEpochMilliseconds(1_000), "X".repeat(500)))
            assertEquals(MAX_CODE, device.store.readState().lastErrorCode?.length)
            assertTrue(device.store.recordSuccess(owner, Instant.fromEpochMilliseconds(2_000)))
            val state = device.store.readState()
            assertEquals(Instant.fromEpochMilliseconds(2_000), state.lastSuccessAt)
            assertEquals(Instant.fromEpochMilliseconds(2_000), state.lastAttemptAt)
            assertNull(state.lastErrorCode)
        } finally {
            finish()
        }
    }

    @Test
    fun pendingRowsThatCannotBeReadAreSkippedAndDoNotUseTheLimit() = realTime {
        try {
            val device = device()
            device.provider.use { db ->
                db.accountDao().upsert(accountEntity("a1").copy(openingDate = "not-a-date"))
                db.accountDao().upsert(accountEntity("a2").copy(openingDate = "not-a-date"))
                db.accountDao().upsert(accountEntity("a3"))
                db.categoryDao().upsert(categoryEntity("c1"))
            }

            val batch = device.store.readPending(limit = 2)

            assertEquals(listOf("c1"), batch.categories.map { it.value.id })
            assertEquals(listOf("a3"), batch.accounts.map { it.value.id })
            assertEquals(2, batch.unreadRecords)
        } finally {
            finish()
        }
    }

    @Test
    fun pendingRowsWithAnIdToSkipAreLeftOutWithoutHoldingBackTheNextTable() = realTime {
        try {
            val device = device()
            device.provider.use { db ->
                db.categoryDao().upsert(categoryEntity("c1"))
                db.accountDao().upsert(accountEntity("a1"))
            }

            val batch = device.store.readPending(limit = 10, skip = setOf("c1"))

            assertTrue(batch.categories.isEmpty())
            assertEquals(listOf("a1"), batch.accounts.map { it.value.id })
        } finally {
            finish()
        }
    }

    @Test
    fun theServerBatchReadsOnlyTheRowsOfTheRequestedIdsAndReportsTheUnreadableOnes() = realTime {
        try {
            val device = device()
            device.provider.use { db ->
                db.accountDao().upsert(accountEntity("a1"))
                db.accountDao().upsert(accountEntity("a2"))
                db.accountDao().upsert(accountEntity("a3").copy(openingDate = "not-a-date"))
            }
            var seen: SyncSnapshot? = null

            device.store.applyFromServer(device.store.owner(), SyncIds(accounts = setOf("a1", "a3", "missing"))) {
                seen = it
                ServerDecision(ServerWrites(), result = Unit)
            }

            assertEquals(listOf("a1"), seen?.accounts?.map { it.value.id })
            assertEquals(setOf("a3"), seen?.unreadIds)
            assertEquals(1, seen?.unreadRecords)
        } finally {
            finish()
        }
    }

    @Test
    fun aServerDeletionOverAPendingRowIsStoredAndTheMarkDropped() = realTime {
        try {
            val device = device()
            device.provider.use { db -> db.accountDao().upsert(accountEntity("a1")) }
            val deleted = ServerRecord(account("a1"), deletedAt = Instant.fromEpochMilliseconds(8), version = 40)

            device.store.applyFromServer(device.store.owner(), SyncIds(accounts = setOf("a1"))) {
                ServerDecision(ServerWrites(accounts = listOf(deleted)), result = Unit)
            }

            val stored = device.provider.use { db -> db.accountDao().find("a1") }
            assertEquals(8L, stored?.deletedAt)
            assertEquals(40L, stored?.version)
            assertEquals(0L, stored?.pendingSeq)
        } finally {
            finish()
        }
    }

    @Test
    fun aRowWithATypeThisAppDoesNotKnowIsStoredAsItCameAndStaysUnreadable() = realTime {
        try {
            val device = device()
            val owner = device.store.owner()
            val unknown = ServerRecord(account("a1"), deletedAt = null, version = 7, rawKind = "PREPAID")

            device.store.applyFromServer(owner, SyncIds(accounts = setOf("a1"))) {
                ServerDecision(ServerWrites(accounts = listOf(unknown), cursor = "c1"), result = Unit)
            }

            val stored = device.provider.use { db -> db.accountDao().find("a1") }
            assertEquals("PREPAID", stored?.kind)
            assertEquals(7L, stored?.version)
            assertEquals(0L, stored?.pendingSeq)
            assertEquals("c1", device.store.readState().cursor)
            assertEquals(0, device.store.readPending(limit = 10).size)
            var seen: SyncSnapshot? = null
            device.store.applyFromServer(owner, SyncIds(accounts = setOf("a1"))) {
                seen = it
                ServerDecision(ServerWrites(), result = Unit)
            }
            assertEquals(setOf("a1"), seen?.unreadIds)
        } finally {
            finish()
        }
    }

    @Test
    fun pendingStampRisesWhenARowThatWasAlreadyPendingIsEditedAndFallsWhenConfirmed() = realTime {
        try {
            val device = device()
            val stamp = device.store.observePendingStamp()
            assertEquals(0L, withTimeout(WAIT_MS) { stamp.first() })
            device.provider.use { db -> db.accountDao().upsert(accountEntity("a1")) }
            assertEquals(1L, withTimeout(WAIT_MS) { stamp.first { it == 1L } })

            device.provider.use { db -> db.accountDao().upsert(accountEntity("a1").copy(name = "Edited")) }
            assertEquals(2L, withTimeout(WAIT_MS) { stamp.first { it == 2L } })
            assertEquals(1, device.store.readPending(limit = 10).size)

            val batch = device.store.readPending(limit = 10)
            device.store.confirmSent(
                device.store.owner(),
                SentRows(accounts = batch.accounts.map { SentRow(it.value.id, it.pendingChange, 3) }),
            )
            assertEquals(0L, withTimeout(WAIT_MS) { stamp.first { it == 0L } })
        } finally {
            finish()
        }
    }

    private companion object {
        const val WAIT_MS = 10_000L
        const val HOLD_MS = 300L
        const val MAX_CODE = 64
    }
}
