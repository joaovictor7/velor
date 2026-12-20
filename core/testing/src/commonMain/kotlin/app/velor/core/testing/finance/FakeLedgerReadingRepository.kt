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
    val unreadRecords = MutableStateFlow(unreadRecords)

    override fun observe(): Flow<LedgerReading> =
        combine(accounts.observeAll(), transactions.observeAll(), unreadRecords) { list, entries, unread ->
            LedgerReading(list, entries, unread)
        }
}
