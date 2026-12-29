package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.SeriesDraft
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.model.failure
import app.velor.core.domain.finance.model.flatMap
import app.velor.core.domain.finance.model.success
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TagRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.inverse
import app.velor.core.domain.finance.rule.isSimpleEntry

class ConvertToSeriesUseCase(
    private val series: TransactionSeriesRepository,
    private val transactions: FinancialTransactionRepository,
    accounts: FinancialAccountRepository,
    categories: CategoryRepository,
    clock: FinanceClock,
    ids: IdGenerator,
    tags: TagRepository,
) {
    private val creator = SeriesCreator(accounts, categories, clock, ids, tags)

    suspend operator fun invoke(transactionId: String, draft: SeriesDraft): FinanceResult<SavedSeries> =
        series.exclusively {
            val stored = transactions.get(transactionId)
                ?: return@exclusively FinanceError.TransactionNotFound.failure()
            if (!stored.isSimpleEntry() || stored.type == TransactionType.TRANSFER) {
                return@exclusively FinanceError.NotEditableTransaction.failure()
            }
            creator.plan(draft, stored).flatMap { write ->
                series.apply(write)
                SavedSeries(write, write.inverse(null, listOf(stored), write.at)).success()
            }
        }
}
