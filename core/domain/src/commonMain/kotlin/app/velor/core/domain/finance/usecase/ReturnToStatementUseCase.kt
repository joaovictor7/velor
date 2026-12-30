package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.SavedTransaction
import app.velor.core.domain.finance.model.failure
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.isOnStatement
import app.velor.core.domain.finance.rule.offStatementDate

data class ReturnedToStatement(val saved: SavedTransaction, val onStatement: Boolean)

class ReturnToStatementUseCase(
    private val transactions: FinancialTransactionRepository,
    private val accounts: FinancialAccountRepository,
    private val series: TransactionSeriesRepository,
    private val clock: FinanceClock,
) {
    suspend operator fun invoke(id: String): FinanceResult<ReturnedToStatement> {
        val stored = transactions.get(id) ?: return FinanceError.TransactionNotFound.failure()
        val owner = stored.seriesId?.let { series.get(it) }
        val account = accounts.get(stored.accountId)
        offStatementDate(stored, owner, account) ?: return FinanceError.NoChange.failure()
        val updated = stored.copy(autoSettle = true, updatedAt = clock.now())
        transactions.upsert(updated)
        val onStatement = isOnStatement(updated, account, clock.today())
        return FinanceResult.Success(ReturnedToStatement(SavedTransaction(updated, stored), onStatement))
    }
}
