package app.velor.feature.transactions.domain.quickentry

import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn

/**
 * The [QuickEntryContext] of the moment: usable accounts, categories, the description history and today, renewed when
 * any of them changes. Built on [dispatcher]; collect it only while the quick entry is open and interpret with the
 * latest value, since building it reads every transaction once.
 */
internal class GetQuickEntryContextUseCase(
    private val accounts: FinancialAccountRepository,
    private val categories: CategoryRepository,
    private val transactions: FinancialTransactionRepository,
    private val clock: FinanceClock,
    private val dispatcher: CoroutineDispatcher,
    private val vocabulary: QuickEntryVocabulary = PortugueseQuickEntryVocabulary,
) {
    operator fun invoke(): Flow<QuickEntryContext> = combine(
        accounts.observeAll(),
        categories.observeAll(),
        transactions.observeAll(),
        clock.observeToday(),
    ) { accountList, categoryList, transactionList, today ->
        buildQuickEntryContext(today, accountList, categoryList, transactionList, vocabulary)
    }.flowOn(dispatcher)
}
