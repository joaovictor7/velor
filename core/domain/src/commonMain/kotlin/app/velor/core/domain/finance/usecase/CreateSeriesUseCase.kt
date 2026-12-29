package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.SeriesDraft
import app.velor.core.domain.finance.model.flatMap
import app.velor.core.domain.finance.model.success
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.TagRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.SeriesWrite
import app.velor.core.domain.finance.rule.inverse

data class SavedSeries(val write: SeriesWrite, val undo: SeriesWrite)

class CreateSeriesUseCase(
    private val series: TransactionSeriesRepository,
    accounts: FinancialAccountRepository,
    categories: CategoryRepository,
    clock: FinanceClock,
    ids: IdGenerator,
    tags: TagRepository,
) {
    private val creator = SeriesCreator(accounts, categories, clock, ids, tags)

    suspend operator fun invoke(draft: SeriesDraft): FinanceResult<SavedSeries> =
        creator.plan(draft, stored = null).flatMap { write ->
            series.apply(write)
            SavedSeries(write, write.inverse(previousSeries = null, previousTransactions = emptyList(), at = write.at))
                .success()
        }
}
