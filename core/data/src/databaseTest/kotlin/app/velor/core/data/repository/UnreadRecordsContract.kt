package app.velor.core.data.repository

import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.data.database.UnreadRecordsReporter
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
import app.velor.core.domain.finance.exchange.ExportResult
import app.velor.core.domain.finance.exchange.ImportDecision
import app.velor.core.domain.finance.exchange.ImportIssueReason
import app.velor.core.domain.finance.exchange.ImportRow
import app.velor.core.domain.finance.exchange.ImportWrites
import app.velor.core.domain.finance.repository.LedgerReading
import app.velor.core.domain.finance.usecase.CompleteMonthlyOccurrencesUseCase
import app.velor.core.domain.finance.usecase.ExportFinanceDataUseCase
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.AuthUser
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.testing.finance.ExchangeScenario
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.ScenarioIds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes

abstract class UnreadRecordsContract {

    abstract suspend fun open(userId: String): DatabaseOpenResult

    abstract fun discard(userId: String)

    private val users = mutableListOf<String>()
    private val devices = mutableListOf<Device>()

    private val gateway = object : UserDatabaseGateway<VelorDatabase> {
        override suspend fun open(userId: String): UserDatabaseOpen<VelorDatabase> =
            this@UnreadRecordsContract.open(userId).toOpen()

        override suspend fun preserveUnreadable(userId: String) = Unit

        override suspend fun delete(userId: String) = Unit

        override fun close(database: VelorDatabase) = database.close()
    }

    private val dispatchers = object : DispatcherProvider {
        override val io: CoroutineDispatcher = Dispatchers.Default
        override val main: CoroutineDispatcher = Dispatchers.Default
        override val default: CoroutineDispatcher = Dispatchers.Default
    }

    private class Auth(userId: String) : AuthRepository {
        override val authState = MutableStateFlow<AuthState>(
            AuthState.SignedIn(AuthUser(userId, null, null, true, emptyList())),
        )

        override suspend fun signIn(email: String, password: String) = Unit
        override suspend fun signInWithGoogle(idToken: String, nonce: String) = Unit

        override suspend fun signUp(displayName: String, email: String, password: String) = Unit

        override suspend fun resendVerification() = Unit

        override suspend fun refreshEmailVerified() = true

        override suspend fun sendPasswordReset(email: String) = Unit

        override suspend fun signOut() = Unit

        override suspend fun invalidateSession() = Unit
    }

    private object NoFailureReport : UserDatabaseFailureReporter {
        override suspend fun report(failure: UserDatabaseFailure, cause: Throwable) = Unit
    }

    private class Reports : UnreadRecordsReporter {
        val calls = mutableListOf<List<String>>()

        override suspend fun report(errorTypes: Collection<String>) {
            calls += errorTypes.toList()
        }
    }

    private inner class Device(userId: String) {
        val clock = FakeFinanceClock(ExchangeScenario.today, ExchangeScenario.now)
        val reports = Reports()
        val provider = UserDatabaseProvider(dispatchers, Auth(userId), gateway, NoFailureReport)
        val ledger = LedgerReadingRepositoryImpl(provider, reports)
        val accounts = FinancialAccountRepositoryImpl(provider)
        val transactions = FinancialTransactionRepositoryImpl(provider)
        val series = TransactionSeriesRepositoryImpl(provider)
        val categories = CategoryRepositoryImpl(provider)
        val data = FinanceDataRepositoryImpl(provider)

        suspend fun <R> raw(block: suspend (VelorDatabase) -> R): R = provider.use(block)

        suspend fun seedMixed() = raw { db ->
            db.accountDao().upsert(account("a1"))
            db.accountDao().upsert(account("a-bad", openingDate = "someday"))
            db.categoryDao().upsert(category("c1"))
            db.categoryDao().upsert(category("c-bad", flow = "SIDEWAYS"))
            db.transactionSeriesDao().upsert(series("s1"))
            db.transactionSeriesDao().upsert(series("s-bad", kind = "WEEKLY"))
            db.transactionDao().upsert(transaction("t1"))
            db.transactionDao().upsert(transaction("t-type", type = "ALIEN"))
            db.transactionDao().upsert(transaction("t-date", date = "not-a-date"))
        }
    }

    private suspend fun device(name: String): Device {
        val id = "unread-$name-${Clock.System.now().toEpochMilliseconds()}-${users.size}"
        users += id
        return Device(id).also {
            devices += it
            it.provider.state.first { state -> state is UserDatabaseState.Ready }
        }
    }

    private suspend fun finish() {
        devices.forEach { it.provider.close() }
        devices.clear()
        users.forEach { discard(it) }
        users.clear()
    }

    private suspend fun Channel<LedgerReading>.receiveUntil(accept: (LedgerReading) -> Boolean): LedgerReading {
        while (true) {
            val reading = receive()
            if (accept(reading)) return reading
        }
    }

    @Test
    fun rowsThatCannotBeReadAreLeftOutAndTheRestAppears() = runTest(timeout = 5.minutes) {
        try {
            val device = device("left-out")
            device.seedMixed()

            val reading = device.ledger.observe().first()

            assertEquals(listOf("a1"), reading.accounts.map { it.id })
            assertEquals(listOf("t1"), reading.transactions.map { it.id })
            assertEquals(5, reading.unreadRecords)
            assertEquals(listOf("c1"), device.categories.observeAll().first().map { it.id })
            assertEquals(listOf("s1"), device.series.observeAll().first().map { it.id })
            assertEquals(listOf("t1"), device.transactions.getByAccount("a1").map { it.id })
            assertNull(device.transactions.get("t-type"))
            assertNull(device.accounts.get("a-bad"))
            assertEquals(5, device.data.readSnapshot().unreadRecords)
        } finally {
            finish()
        }
    }

    @Test
    fun theErrorIsReportedWithoutPersonalDataAndOnlyWhenItChanges() = runTest(timeout = 5.minutes) {
        try {
            val device = device("report")
            device.raw { db ->
                db.accountDao().upsert(account("a1", name = "Secret Bank"))
                db.transactionDao().upsert(transaction("t-secret", type = "ALIEN", description = "Dinner with Maria"))
            }
            val emitted = Channel<LedgerReading>(Channel.UNLIMITED)
            val collecting = CoroutineScope(Dispatchers.Default).launch {
                device.ledger.observe().collect { emitted.send(it) }
            }
            try {
                withContext(Dispatchers.Default) {
                    withTimeout(WAIT_MS) {
                        assertEquals(1, emitted.receive().unreadRecords)
                        assertEquals(1, device.reports.calls.size)
                        assertTrue(device.reports.calls.single().single().matches(Regex("transactions:[A-Za-z]+")))

                        device.raw { it.transactionDao().upsert(transaction("t-good")) }
                        emitted.receiveUntil { reading -> reading.transactions.any { it.id == "t-good" } }
                        assertEquals(1, device.reports.calls.size)

                        device.raw { it.transactionDao().upsert(transaction("t-other", type = "OTHER")) }
                        assertEquals(2, emitted.receiveUntil { it.unreadRecords == 2 }.unreadRecords)
                        assertEquals(2, device.reports.calls.size)
                    }
                }
            } finally {
                collecting.cancel()
            }
            val everything = device.reports.calls.flatten().joinToString()
            assertFalse("Maria" in everything || "Secret" in everything, everything)
        } finally {
            finish()
        }
    }

    @Test
    fun transactionsOfAnAccountThatCannotBeReadLeaveTheLedger() = runTest(timeout = 5.minutes) {
        try {
            val device = device("orphans")
            device.raw { db ->
                db.accountDao().upsert(account("a1"))
                db.accountDao().upsert(account("a-bad", openingDate = "someday"))
                db.transactionDao().upsert(transaction("t1"))
                db.transactionDao().upsert(transaction("t-orphan", accountId = "a-bad"))
            }

            val reading = device.ledger.observe().first()

            assertEquals(listOf("t1"), reading.transactions.map { it.id })
            assertEquals(1, reading.unreadRecords)
        } finally {
            finish()
        }
    }

    @Test
    fun subscribingAgainDoesNotReportTheSameErrorTwice() = runTest(timeout = 5.minutes) {
        try {
            val device = device("resubscribe")
            device.raw { db ->
                db.accountDao().upsert(account("a1"))
                db.transactionDao().upsert(transaction("t-type", type = "ALIEN"))
            }

            device.ledger.observe().first()
            device.ledger.observe().first()

            assertEquals(1, device.reports.calls.size)
        } finally {
            finish()
        }
    }

    @Test
    fun theRepositoryTellsWhenAnAccountHasATransactionThatCannotBeRead() = runTest(timeout = 5.minutes) {
        try {
            val device = device("has-unreadable")
            device.raw { db ->
                db.accountDao().upsert(account("a1"))
                db.accountDao().upsert(account("a2"))
                db.transactionDao().upsert(transaction("t-type", type = "ALIEN"))
                db.transactionDao().upsert(transaction("t2", accountId = "a2"))
            }

            assertTrue(device.transactions.hasUnreadable("a1"))
            assertFalse(device.transactions.hasUnreadable("a2"))
        } finally {
            finish()
        }
    }

    @Test
    fun theMonthlyGeneratorKeepsGoingPastASeriesWithAnUnreadableDate() = runTest(timeout = 5.minutes) {
        try {
            val device = device("generator")
            device.raw { db ->
                db.transactionSeriesDao().upsert(series("s-bad", startDate = "not-a-date"))
                db.transactionSeriesDao().upsert(series("s-good"))
            }

            CompleteMonthlyOccurrencesUseCase(device.series, device.clock, ScenarioIds()).invoke()

            device.raw { db ->
                assertTrue(db.transactionDao().getBySeries("s-good").isNotEmpty())
                assertTrue(db.transactionDao().getBySeries("s-bad").isEmpty())
            }
        } finally {
            finish()
        }
    }

    @Test
    fun editingDeletingAnAccountAndBatchWritesLeaveTheUnreadableRowUntouched() = runTest(timeout = 5.minutes) {
        try {
            val device = device("untouched")
            device.raw { db ->
                db.accountDao().upsert(account("a1"))
                db.transactionDao().upsert(transaction("t1"))
                db.transactionDao().rawUpsert(transaction("t-bad", type = "ALIEN").copy(updatedAt = 7, version = 3))
            }
            val before = assertNotNull(device.raw { it.transactionDao().find("t-bad") })

            val edited = assertNotNull(device.transactions.get("t1")).copy(description = "edited")
            device.transactions.upsert(edited)
            val owner = device.data.readSnapshot().owner
            device.data.importData(owner) {
                ImportDecision(
                    ImportWrites(
                        transactions = listOf(ImportRow(edited.copy(description = "batch"), restore = false)),
                        at = ExchangeScenario.now,
                    ),
                    Unit,
                )
            }
            device.accounts.delete("a1", ExchangeScenario.now)

            assertEquals("batch", device.raw { it.transactionDao().find("t1") }?.description)
            assertEquals(before, device.raw { it.transactionDao().find("t-bad") })
            assertNotNull(device.raw { it.accountDao().find("a1") }?.deletedAt)
        } finally {
            finish()
        }
    }

    @Test
    fun exportIsRefusedWhileARowCannotBeRead() = runTest(timeout = 5.minutes) {
        try {
            val device = device("export")
            device.seedMixed()

            val result = ExportFinanceDataUseCase(device.series, device.data, device.clock, Dispatchers.Default).invoke()

            val failed = assertIs<ExportResult.Failed>(result)
            assertEquals(listOf(ImportIssueReason.UnreadRecords), failed.issues.map { it.reason })
        } finally {
            finish()
        }
    }

    private fun account(id: String, name: String = "Account $id", openingDate: String = "2026-01-01") = AccountEntity(
        id = id, name = name, sigla = "AC", kind = "CHECKING", currency = "BRL", openingBalanceCents = 0,
        openingDate = openingDate, includeInTotal = true, settleInstallmentsFrom = null, archivedAt = null,
        createdAt = 1, updatedAt = 1,
    )

    private fun category(id: String, flow: String = "EXPENSE") = CategoryEntity(
        id = id, name = "Category $id", sigla = "CA", flow = flow, systemKey = null, createdAt = 1, updatedAt = 1,
    )

    private fun series(id: String, kind: String = "MONTHLY", startDate: String = "2026-06-01") =
        TransactionSeriesEntity(
            id = id, kind = kind, description = "Rent", accountId = "a1", categoryId = "c1",
            excludedFromTotals = false, amountCents = -1000, currency = "BRL", installments = null,
            startDate = startDate, endDate = null, dayOfMonth = 1, createdAt = 1, updatedAt = 1,
        )

    private fun transaction(
        id: String,
        type: String = "EXPENSE",
        date: String = "2026-06-10",
        description: String = "",
        accountId: String = "a1",
    ) = TransactionEntity(
        id = id, type = type, amountCents = -1000, date = date, settledOn = null, accountId = accountId,
        counterAccountId = null, categoryId = "c1", currency = "BRL", description = description,
        excludedFromTotals = false, seriesId = null, installmentNumber = null, occurrenceMonth = null,
        autoSettle = true, createdAt = 1, updatedAt = 1,
    )

    private companion object {
        const val WAIT_MS = 20_000L
    }
}
