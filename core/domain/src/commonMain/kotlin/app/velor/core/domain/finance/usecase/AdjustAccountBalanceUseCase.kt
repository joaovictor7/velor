package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.adjustBalance
import kotlinx.coroutines.flow.first

/**
 * Writes the settled adjustment that makes the balance of the account equal the real one, over the current ledger.
 * Fails with [FinanceError.NoBalanceDifference] when nothing changes and with [FinanceError.UnreadableRecords] while a
 * transaction of the account cannot be read, because the balance would be wrong.
 */
class AdjustAccountBalanceUseCase(
    private val accounts: FinancialAccountRepository,
    private val transactions: FinancialTransactionRepository,
    private val clock: FinanceClock,
    private val ids: IdGenerator,
) {
    suspend operator fun invoke(accountId: String, realBalanceCents: Long): FinanceResult<FinancialTransaction> {
        val accountList = accounts.observeAll().first()
        val account = accountList.firstOrNull { it.id == accountId }
            ?: return FinanceResult.Failure(FinanceError.AccountNotFound)
        if (transactions.hasUnreadable(accountId)) return FinanceResult.Failure(FinanceError.UnreadableRecords)
        val ledger = Ledger(accountList, transactions.observeAll().first(), clock.today())
        val result = adjustBalance(ledger, account, realBalanceCents, ids, clock.now())
        val adjustment = (result as? FinanceResult.Success)?.value ?: return result
        transactions.upsert(adjustment)
        return result
    }
}
