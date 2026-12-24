package app.velor.core.domain.finance.repository

import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import kotlinx.coroutines.flow.Flow

/**
 * Accounts and transactions not deleted, as they were at one moment. [unsentTransactionIds] and [unsentAccountIds] are
 * the ones in [transactions] and [accounts] with a local change not yet confirmed by the server.
 */
class LedgerReading(
    val accounts: List<FinancialAccount>,
    val transactions: List<FinancialTransaction>,
    val unsentTransactionIds: Set<String> = emptySet(),
    val unsentAccountIds: Set<String> = emptySet(),
)

interface LedgerReadingRepository {

    /** Emits on subscription and after every change to accounts or transactions, never a half-applied write. */
    fun observe(): Flow<LedgerReading>
}
