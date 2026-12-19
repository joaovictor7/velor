package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.rule.defaultEntryAccountId
import app.velor.core.domain.finance.rule.lastUsedAccountId
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/** The account a new entry starts on: the last one used while it is not archived, otherwise the first one. */
class GetDefaultEntryAccountUseCase(
    private val accounts: FinancialAccountRepository,
    private val transactions: FinancialTransactionRepository,
    private val dispatcher: CoroutineDispatcher,
) {
    suspend operator fun invoke(): String? {
        val accountList = accounts.observeAll().first()
        val transactionList = transactions.observeAll().first()
        return withContext(dispatcher) { defaultEntryAccountId(accountList, lastUsedAccountId(transactionList)) }
    }
}
