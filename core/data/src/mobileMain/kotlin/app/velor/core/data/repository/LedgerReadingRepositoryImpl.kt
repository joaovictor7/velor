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

internal class LedgerReadingRepositoryImpl(
    private val databases: UserDatabaseProvider<VelorDatabase>,
    private val reporter: UnreadRecordsReporter,
) : LedgerReadingRepository {

    override fun observe(): Flow<LedgerReading> = databases.observe { db ->
        var reported = emptyList<String>()
        db.observeLedgerRows().map { rows ->
            val accounts = rows.accounts.readable("accounts") { it.toDomain() }
            val transactions = rows.transactions.readable("transactions") { it.toDomain() }
            val errors = (accounts.errorTypes + transactions.errorTypes).sorted()
            if (errors != reported) {
                reported = errors
                if (errors.isNotEmpty()) {
                    try {
                        reporter.report(errors)
                    } catch (cancelled: CancellationException) {
                        throw cancelled
                    } catch (_: Exception) {
                    }
                }
            }
            LedgerReading(accounts.rows, transactions.rows, errors.size)
        }
    }
}
