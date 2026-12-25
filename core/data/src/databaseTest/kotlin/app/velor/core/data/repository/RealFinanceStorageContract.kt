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
import app.velor.core.domain.repository.AuthRepository
import app.velor.core.testing.finance.FinanceDevice
import app.velor.core.testing.finance.FinanceStorageContract
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

abstract class RealFinanceStorageContract : FinanceStorageContract() {

    abstract suspend fun openDatabase(userId: String): DatabaseOpenResult

    abstract fun discard(userId: String)

    private val dispatchers = object : DispatcherProvider {
        override val io: CoroutineDispatcher = Dispatchers.Default
        override val main: CoroutineDispatcher = Dispatchers.Default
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
            ledger = LedgerReadingRepositoryImpl(provider),
            close = {
                provider.close()
                opened.forEach { discard(it) }
            },
        )
    }
}
