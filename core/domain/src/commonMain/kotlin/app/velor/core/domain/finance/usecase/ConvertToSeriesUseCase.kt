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
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.inverse
import app.velor.core.domain.finance.rule.isSimpleEntry

/**
 * Turns the saved entry [transactionId] into the first installment or occurrence of the series of [draft], in a single
 * atomic write: the entry keeps its id and creation time (and its payment date when [SeriesDraft.firstSettled]), the
 * rest of the series is created around it, and the draft holds the values the entry takes (amount, type, date,
 * account, category, description, "outside the totals"). The rules are those of [CreateSeriesUseCase]. The result
 * feeds [UndoCreateSeriesUseCase], which gives the entry back as it was. Returns [FinanceError.TransactionNotFound]
 * for a missing entry and [FinanceError.NotEditableTransaction] for one that already belongs to a series, a transfer
 * or a balance adjustment, besides the errors of [CreateSeriesUseCase].
 */
class ConvertToSeriesUseCase(
    private val series: TransactionSeriesRepository,
    private val transactions: FinancialTransactionRepository,
    accounts: FinancialAccountRepository,
    categories: CategoryRepository,
    clock: FinanceClock,
    ids: IdGenerator,
) {
    private val creator = SeriesCreator(accounts, categories, clock, ids)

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
