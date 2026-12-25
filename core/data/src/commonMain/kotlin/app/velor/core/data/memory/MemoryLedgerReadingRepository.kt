package app.velor.core.data.memory

import app.velor.core.domain.finance.repository.LedgerReading
import app.velor.core.domain.finance.repository.LedgerReadingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

internal class MemoryLedgerReadingRepository(
    private val storage: MemoryFinanceStorage,
) : LedgerReadingRepository {

    override fun observe(): Flow<LedgerReading> = storage.observe { it.accounts to it.transactions }
        .map { (accounts, transactions) ->
            LedgerReading(
                accounts = accounts.live,
                transactions = transactions.live,
                unsentTransactionIds = transactions.liveRows.filter { it.pendingSeq > 0 }.map { it.value.id }.toSet(),
                unsentAccountIds = accounts.liveRows.filter { it.pendingSeq > 0 }.map { it.value.id }.toSet(),
            )
        }
}
