package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.rule.Ledger
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** The [Ledger] over every account and transaction not deleted, as of today, renewed on every change. */
class ObserveLedgerUseCase(
    private val accounts: FinancialAccountRepository,
    private val transactions: FinancialTransactionRepository,
    private val clock: FinanceClock,
) {
    operator fun invoke(): Flow<Ledger> =
        combine(accounts.observeAll(), transactions.observeAll()) { accountList, transactionList ->
            Ledger(accountList, transactionList, clock.today())
        }
}
