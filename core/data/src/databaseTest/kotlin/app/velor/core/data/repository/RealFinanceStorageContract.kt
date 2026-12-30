package app.velor.core.data.repository

import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.data.database.FinanceStorageImpl
import app.velor.core.data.database.UserDatabaseFailureReporter
import app.velor.core.data.database.UserDatabaseGateway
import app.velor.core.data.database.UserDatabaseOpen
import app.velor.core.data.database.UserDatabaseProvider
import app.velor.core.data.database.toOpen
import app.velor.core.database.DatabaseOpenResult
import app.velor.core.database.VelorDatabase
import app.velor.core.domain.finance.model.Alert
import app.velor.core.domain.finance.model.AlertType
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.testing.finance.FinanceDevice
import app.velor.core.testing.finance.FakeStorageAuthRepository
import app.velor.core.testing.finance.FinanceStorageContract
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.random.Random
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

abstract class RealFinanceStorageContract : FinanceStorageContract() {

    abstract suspend fun openDatabase(userId: String): DatabaseOpenResult

    abstract fun discard(userId: String)

    private val dispatchers = object : DispatcherProvider {
        override val io: CoroutineDispatcher = Dispatchers.Default
        override val default: CoroutineDispatcher = Dispatchers.Default
    }

    override fun device(auth: AuthRepository): FinanceDevice {
        val opened = mutableSetOf<String>()
        val gateway = object : UserDatabaseGateway<VelorDatabase> {
            override suspend fun open(userId: String): UserDatabaseOpen<VelorDatabase> {
                opened += userId
                return openDatabase(userId).toOpen()
            }

            override suspend fun preserveUnreadable(userId: String) = Unit

            override suspend fun delete(userId: String) = Unit

            override fun close(database: VelorDatabase) = database.close()
        }
        val provider = UserDatabaseProvider(dispatchers, auth, gateway, UserDatabaseFailureReporter { _, _ -> })
        val series = TransactionSeriesRepositoryImpl(provider)
        return FinanceDevice(
            storage = FinanceStorageImpl(provider),
            store = SyncLocalStoreImpl(provider, series),
            accounts = FinancialAccountRepositoryImpl(provider),
            categories = CategoryRepositoryImpl(provider),
            transactions = FinancialTransactionRepositoryImpl(provider),
            series = series,
            data = FinanceDataRepositoryImpl(provider),
            tags = TagRepositoryImpl(provider),
            ledger = LedgerReadingRepositoryImpl(provider),
            close = {
                provider.close()
                opened.forEach { discard(it) }
            },
        )
    }

    @Test
    fun alertsGoThroughTheDatabaseOfTheSignedInUser() = runTest {
        val user = "user-alerts-${Random.nextLong()}"
        val auth = FakeStorageAuthRepository(user)
        val gateway = object : UserDatabaseGateway<VelorDatabase> {
            override suspend fun open(userId: String) = openDatabase(userId).toOpen()

            override suspend fun preserveUnreadable(userId: String) = Unit

            override suspend fun delete(userId: String) = Unit

            override fun close(database: VelorDatabase) = database.close()
        }
        val provider = UserDatabaseProvider(dispatchers, auth, gateway, UserDatabaseFailureReporter { _, _ -> })
        val repository = AlertRepositoryImpl(provider)
        val day = LocalDate(2026, 6, 10)
        val passed = Alert("p", AlertType.STATEMENT_CLOSING, "card", day, Instant.fromEpochMilliseconds(1_000))
        val ahead = Alert("a", AlertType.EXPECTED_INCOME, "entry", day, Instant.fromEpochMilliseconds(9_000))
        val start = Instant.fromEpochMilliseconds(0)

        assertEquals(listOf(passed, ahead), repository.replaceUpcoming(listOf(passed, ahead), start, start))
        repository.markAllRead(Instant.fromEpochMilliseconds(1_000))
        assertEquals(listOf(passed.copy(read = true), ahead), repository.observeAll().first())
        repository.markGroupRead(AlertType.EXPECTED_INCOME, day)
        assertEquals(listOf(true, true), repository.observeAll().first().map { it.read })

        provider.close()
        discard(user)
    }
}
