package app.velor.core.data.repository

import app.velor.core.data.database.UserDatabaseProvider
import app.velor.core.data.database.observe
import app.velor.core.data.mapper.toDomain
import app.velor.core.database.VelorDatabase
import app.velor.core.database.observeLedgerRows
import app.velor.core.domain.finance.repository.LedgerReading
import app.velor.core.domain.finance.repository.LedgerReadingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class LedgerReadingRepositoryImpl(
    private val databases: UserDatabaseProvider<VelorDatabase>,
) : LedgerReadingRepository {

    override fun observe(): Flow<LedgerReading> = databases.observe { db ->
        db.observeLedgerRows().map { rows ->
            LedgerReading(
                accounts = rows.accounts.map { it.toDomain() },
                transactions = rows.transactions.map { it.toDomain() },
                unsentTransactionIds = rows.transactions.filter { it.pendingSeq > 0 }.map { it.id }.toSet(),
                unsentAccountIds = rows.accounts.filter { it.pendingSeq > 0 }.map { it.id }.toSet(),
            )
        }
    }
}
