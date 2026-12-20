package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.canDeleteAccount
import kotlinx.coroutines.flow.first

/** Deletes the account only when it has no transactions and no series; returns whether it was deleted. */
class DeleteAccountUseCase(
    private val accounts: FinancialAccountRepository,
    private val transactions: FinancialTransactionRepository,
    private val series: TransactionSeriesRepository,
    private val clock: FinanceClock,
) {
    suspend operator fun invoke(accountId: String): Boolean {
        if (!canDeleteAccount(accountId, transactions.hasTransactions(accountId), series.observeAll().first())) {
            return false
        }
        accounts.delete(accountId, clock.now())
        return true
    }
}
