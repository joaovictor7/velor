package app.velor.core.testing.finance

import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.LedgerReading
import app.velor.core.domain.finance.repository.LedgerReadingRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine

class FakeLedgerReadingRepository(
    private val accounts: FinancialAccountRepository,
    private val transactions: FinancialTransactionRepository,
    unreadRecords: Int = 0,
) : LedgerReadingRepository {
    private val unreadRecords = MutableStateFlow(unreadRecords)
    val unsentTransactionIds = MutableStateFlow<Set<String>>(emptySet())
    val unsentAccountIds = MutableStateFlow<Set<String>>(emptySet())

    override fun observe(): Flow<LedgerReading> =
        combine(
            accounts.observeAll(),
            transactions.observeAll(),
            this.unreadRecords,
            unsentTransactionIds,
            unsentAccountIds,
        ) { list, entries, unread, unsent, unsentAccounts ->
            LedgerReading(list, entries, unread, unsent, unsentAccounts)
        }
}
