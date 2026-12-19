package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.failure
import app.velor.core.domain.finance.model.success
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.OccurrenceEdit
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.rule.entryCategoryFlow
import app.velor.core.domain.finance.rule.inverse
import app.velor.core.domain.finance.rule.planOccurrenceEdit
import kotlinx.coroutines.flow.first

/**
 * Edits the transaction [targetId] of a series with [planOccurrenceEdit], in a single atomic write; settled
 * transactions never change. The result feeds [UndoSeriesChangeUseCase]. Returns [FinanceError.TransactionNotFound] for
 * a missing transaction or series, [FinanceError.NotEditableTransaction] for one that is not part of a series,
 * [FinanceError.AccountNotFound] for a missing account or an archived one the target did not already use,
 * [FinanceError.CategoryNotFound] for a missing category or one of the other flow and the plan's error otherwise.
 */
class EditSeriesOccurrenceUseCase(
    private val series: TransactionSeriesRepository,
    private val transactions: FinancialTransactionRepository,
    private val accounts: FinancialAccountRepository,
    private val categories: CategoryRepository,
    private val clock: FinanceClock,
) {
    suspend operator fun invoke(
        targetId: String,
        scope: SeriesScope,
        edit: OccurrenceEdit,
    ): FinanceResult<SavedSeries> {
        val target = transactions.get(targetId) ?: return FinanceError.TransactionNotFound.failure()
        val seriesId = target.seriesId ?: return FinanceError.NotEditableTransaction.failure()
        val stored = series.get(seriesId) ?: return FinanceError.TransactionNotFound.failure()
        val account = accounts.get(edit.accountId)
        if (account == null || (account.isArchived && edit.accountId != target.accountId)) {
            return FinanceError.AccountNotFound.failure()
        }
        val flow = target.type.entryCategoryFlow()
        if (categories.get(edit.categoryId)?.flow != flow) return FinanceError.CategoryNotFound.failure()
        val current = transactions.getBySeries(seriesId)
        val now = clock.now()
        val plan = planOccurrenceEdit(
            series = stored,
            transactions = current,
            targetId = targetId,
            scope = scope,
            edit = edit,
            accounts = accounts.observeAll().first(),
            today = clock.today(),
            now = now,
        )
        return when (plan) {
            is FinanceResult.Failure -> plan
            is FinanceResult.Success -> {
                series.apply(plan.value)
                SavedSeries(plan.value, plan.value.inverse(stored, current, now)).success()
            }
        }
    }
}
