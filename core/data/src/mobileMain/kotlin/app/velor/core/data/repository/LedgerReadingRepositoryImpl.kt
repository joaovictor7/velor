package app.velor.core.data.repository

import app.velor.core.data.database.UnreadRecordsReporter
import app.velor.core.data.database.UserDatabaseProvider
import app.velor.core.data.database.observe
import app.velor.core.data.mapper.readable
import app.velor.core.data.mapper.toDomain
import app.velor.core.database.VelorDatabase
import app.velor.core.database.observeLedgerRows
import app.velor.core.domain.finance.repository.LedgerReading
import app.velor.core.domain.finance.repository.LedgerReadingRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class LedgerReadingRepositoryImpl(
    private val databases: UserDatabaseProvider<VelorDatabase>,
    private val reporter: UnreadRecordsReporter,
) : LedgerReadingRepository {

    private val lock = Mutex()
    private var reported: Pair<VelorDatabase, List<String>>? = null

    override fun observe(): Flow<LedgerReading> = databases.observe { db ->
        db.observeLedgerRows().map { rows ->
            val accounts = rows.accounts.readable("accounts") { it.toDomain() }
            val transactions = rows.transactions.readable("transactions") { it.toDomain() }
            val categories = rows.categories.readable("categories") { it.toDomain() }
            val series = rows.series.readable("series") { it.toDomain() }
            val errors = (accounts.errorTypes + transactions.errorTypes + categories.errorTypes + series.errorTypes)
                .sorted()
            if (shouldReport(db, errors)) {
                try {
                    reporter.report(errors)
                } catch (cancelled: CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                }
            }
            val readableAccounts = accounts.rows.map { it.id }.toSet()
            val unreadAccounts = rows.accounts.map { it.id }.filter { it !in readableAccounts }.toSet()
            val visible = transactions.rows.filter {
                it.accountId !in unreadAccounts && it.counterAccountId !in unreadAccounts
            }
            val visibleIds = visible.map { it.id }.toSet()
            val unsent = rows.transactions.filter { it.pendingSeq > 0 && it.id in visibleIds }.map { it.id }.toSet()
            val unsentAccounts = rows.accounts.filter { it.pendingSeq > 0 && it.id in readableAccounts }
                .map { it.id }.toSet()
            LedgerReading(accounts.rows, visible, errors.size, unsent, unsentAccounts)
        }
    }

    private suspend fun shouldReport(database: VelorDatabase, errors: List<String>): Boolean = lock.withLock {
        val previous = reported
        val repeated = previous != null && previous.first === database && previous.second == errors
        if (!repeated) reported = database to errors
        !repeated && errors.isNotEmpty()
    }
}
