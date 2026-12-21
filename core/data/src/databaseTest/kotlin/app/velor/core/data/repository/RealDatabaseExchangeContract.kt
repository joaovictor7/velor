package app.velor.core.data.repository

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
import app.velor.core.domain.finance.exchange.ExportResult
import app.velor.core.domain.finance.exchange.FinanceSnapshot
import app.velor.core.domain.finance.exchange.ImportDecision
import app.velor.core.domain.finance.exchange.ImportIssueReason
import app.velor.core.domain.finance.exchange.ImportPreview
import app.velor.core.domain.finance.exchange.ImportResult
import app.velor.core.domain.finance.exchange.ImportRow
import app.velor.core.domain.finance.exchange.ImportWrites
import app.velor.core.domain.finance.exchange.StoredRecord
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.usecase.ApplyFinanceImportUseCase
import app.velor.core.domain.finance.usecase.CompleteMonthlyOccurrencesUseCase
import app.velor.core.domain.finance.usecase.ExportFinanceDataUseCase
import app.velor.core.domain.finance.usecase.PrepareFinanceImportUseCase
import app.velor.core.domain.finance.usecase.SeedDefaultCategoriesUseCase
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.model.auth.AuthUser
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.testing.finance.ExchangeScenario
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.ScenarioIds
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.measureTime

abstract class RealDatabaseExchangeContract {

    abstract suspend fun open(userId: String): DatabaseOpenResult

    abstract fun discard(userId: String)

    abstract val platform: String

    private val users = mutableListOf<String>()
    private val devices = mutableListOf<Device>()

    private val gateway = object : UserDatabaseGateway<VelorDatabase> {
        override suspend fun open(userId: String): UserDatabaseOpen<VelorDatabase> = this@RealDatabaseExchangeContract
            .open(userId).toOpen()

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

    private inner class Device(val userId: String) {
        val clock = FakeFinanceClock(ExchangeScenario.today, ExchangeScenario.now)
        val auth = Auth(signedIn(userId))
        val provider = UserDatabaseProvider(dispatchers, auth, gateway, NoReport)
        val data = FinanceDataRepositoryImpl(provider)
        val series = TransactionSeriesRepositoryImpl(provider)
        val categories = CategoryRepositoryImpl(provider)

        fun export() = ExportFinanceDataUseCase(series, data, clock, Dispatchers.Default)

        fun prepare() = PrepareFinanceImportUseCase(data, clock, Dispatchers.Default)

        fun apply() = ApplyFinanceImportUseCase(
            series, data, clock, CompleteMonthlyOccurrencesUseCase(series, clock, ScenarioIds()), Dispatchers.Default,
        )

        suspend fun completeMonthly() = CompleteMonthlyOccurrencesUseCase(series, clock, ScenarioIds()).invoke()

        suspend fun seed() =
            SeedDefaultCategoriesUseCase(categories, ScenarioIds(), clock).invoke { ExchangeScenario.defaultName(it) }

        suspend fun load(snapshot: FinanceSnapshot) {
            val owner = data.readSnapshot().owner
            fun <T> rows(list: List<StoredRecord<T>>) =
                list.map { ImportRow(it.value, restore = false, deletedAt = null) }
            data.importData(owner) {
                val writes = ImportWrites(
                    rows(snapshot.accounts), rows(snapshot.categories), rows(snapshot.series),
                    snapshot.transactions.map { ImportRow(it.value, restore = false, deletedAt = it.deletedAt) },
                    at = ExchangeScenario.now,
                )
                ImportDecision(writes, Unit)
            }
            provider.use { db ->
                snapshot.accounts.filter { it.deletedAt != null }.forEach {
                    db.accountDao().softDelete(it.value.id, it.deletedAt!!.toEpochMilliseconds())
                }
                snapshot.categories.filter { it.deletedAt != null }.forEach {
                    db.categoryDao().softDelete(it.value.id, it.deletedAt!!.toEpochMilliseconds())
                }
            }
        }

        suspend fun bytes(): ByteArray = assertIs<ExportResult.Ready>(export().invoke()).data.bytes
    }

    private object NoReport : UserDatabaseFailureReporter {
        override suspend fun report(failure: UserDatabaseFailure, cause: Throwable) = Unit
    }

    private fun signedIn(userId: String) = AuthState.SignedIn(AuthUser(userId, null, null, true, emptyList()))

    private suspend fun device(name: String): Device {
        val id = "exchange-$name-${Clock.System.now().toEpochMilliseconds()}-${users.size}"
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

    @Test
    fun aNewDeviceGetsTheWholeUsedDeviceBack() = runTest(timeout = 5.minutes) {
        try {
            val old = device("old")
            old.load(ExchangeScenario.usedDevice())
            old.completeMonthly()
            val oldSnapshot = old.data.readSnapshot()
            val zip = old.bytes()
            val fresh = device("new")
            fresh.seed()
            val preview = fresh.prepare().invoke(zip)
            assertEquals(0, preview.issueTotal, preview.issues.toString())
            assertIs<ImportResult.Imported>(fresh.apply().invoke(preview))
            val restored = fresh.data.readSnapshot()
            assertEquals(emptyList(), ExchangeScenario.differences(oldSnapshot, restored, ExchangeScenario.now))
            val again = fresh.prepare().invoke(zip)
            assertEquals(0, again.summary.changed, again.summary.toString())
            val sameDevice = old.prepare().invoke(zip)
            assertEquals(0, sameDevice.issueTotal, sameDevice.issues.toString())
            assertEquals(0, sameDevice.summary.changed, sameDevice.summary.toString())
        } finally {
            finish()
        }
    }

    @Test
    fun aPreviewOfOneUserIsRefusedWhenTheSessionChangedToAnother() = runTest(timeout = 5.minutes) {
        try {
            val source = device("source")
            source.load(ExchangeScenario.usedDevice())
            source.completeMonthly()
            val zip = source.bytes()
            val first = device("first")
            val preview = first.prepare().invoke(zip)
            assertEquals(0, preview.issueTotal, preview.issues.toString())
            val other = "exchange-other-${Clock.System.now().toEpochMilliseconds()}"
            users += other
            first.auth.authState.value = signedIn(other)
            first.provider.state.first { it is UserDatabaseState.Ready && it.userId == other }
            val result = first.apply().invoke(preview)
            val rejected = assertIs<ImportResult.Rejected>(result)
            assertEquals(ImportIssueReason.StorageChanged, rejected.issues.single().reason)
            val snapshot = first.data.readSnapshot()
            assertTrue(snapshot.accounts.isEmpty() && snapshot.transactions.isEmpty() && snapshot.series.isEmpty())
        } finally {
            finish()
        }
    }

    @Test
    fun fiveThousandTransactionsOnTheRealDatabase() = runTest(timeout = 10.minutes) {
        try {
            val used = ExchangeScenario.usedDevice()
            val bulk = List(BULK) { index ->
                FinancialTransaction(
                    id = "bulk-$index", type = TransactionType.EXPENSE, amountCents = -(index + 1L),
                    date = LocalDate(2026, 1 + index % MONTHS, 1 + index % DAYS), accountId = "acc-main",
                    categoryId = "category-food",
                    description = "Lançamento número $index, com \"aspas\"; e = fórmula",
                    createdAt = ExchangeScenario.editedAt, updatedAt = ExchangeScenario.editedAt,
                )
            }
            val big = FinanceSnapshot(
                used.accounts, used.categories, used.series, used.transactions + bulk.map { StoredRecord(it) },
            )
            val old = device("bulk-old")
            val loadTime = measureTime { old.load(big) }
            old.completeMonthly()
            val oldSnapshot = old.data.readSnapshot()
            lateinit var zip: ByteArray
            val exportTime = measureTime { zip = old.bytes() }
            val fresh = device("bulk-new")
            fresh.seed()
            val prepared = fresh.prepare()
            lateinit var preview: ImportPreview
            val prepareTime = measureTime { preview = prepared.invoke(zip) }
            assertEquals(0, preview.issueTotal, preview.issues.toString())
            val applyTime = measureTime { assertIs<ImportResult.Imported>(fresh.apply().invoke(preview)) }
            println(
                "EXCHANGE_DB $platform transactions=${oldSnapshot.live().transactions.size} bytes=${zip.size} " +
                    "load=$loadTime export=$exportTime prepare=$prepareTime apply=$applyTime",
            )
            val restored = fresh.data.readSnapshot()
            assertEquals(emptyList(), ExchangeScenario.differences(oldSnapshot, restored, ExchangeScenario.now))
        } finally {
            finish()
        }
    }

    private companion object {
        const val BULK = 5_000
        const val MONTHS = 12
        const val DAYS = 28
    }
}
