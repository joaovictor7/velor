package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.rule.Ledger
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

/**
 * The [Ledger] over every account and transaction not deleted, as of today, renewed on every change and when the
 * date changes. The ledger is built on [dispatcher].
 */
class ObserveLedgerUseCase(
    private val accounts: FinancialAccountRepository,
    private val transactions: FinancialTransactionRepository,
    private val clock: FinanceClock,
    private val dispatcher: CoroutineDispatcher,
) {
    operator fun invoke(): Flow<Ledger> =
        combine(accounts.observeAll(), transactions.observeAll(), clock.observeToday()) { accountList, list, today ->
            Ledger(accountList, list, today)
        }.flowOn(dispatcher)
}
