package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import kotlinx.coroutines.flow.first

/** Deletes the account only when it has no transactions and no series; returns whether it was deleted. */
class DeleteAccountUseCase(
    private val accounts: FinancialAccountRepository,
    private val transactions: FinancialTransactionRepository,
    private val series: TransactionSeriesRepository,
    private val clock: FinanceClock,
) {
    suspend operator fun invoke(accountId: String): Boolean {
        if (transactions.hasTransactions(accountId)) return false
        if (series.observeAll().first().any { it.accountId == accountId }) return false
        accounts.delete(accountId, clock.now())
        return true
    }
}
