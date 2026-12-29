package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.failure
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TagRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.OccurrenceEdit
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.rule.entryCategoryFlow
import app.velor.core.domain.finance.rule.planOccurrenceEdit

class EditSeriesOccurrenceUseCase(
    series: TransactionSeriesRepository,
    transactions: FinancialTransactionRepository,
    private val accounts: FinancialAccountRepository,
    private val categories: CategoryRepository,
    clock: FinanceClock,
    private val tags: TagRepository,
) {
    private val runner = SeriesChangeRunner(series, transactions, accounts, clock)

    suspend operator fun invoke(
        targetId: String,
        scope: SeriesScope,
        edit: OccurrenceEdit,
    ): FinanceResult<SavedSeries> = runner.run(targetId) { context ->
        val accountId = edit.accountId
        if (accountId != null) {
            val account = accounts.get(accountId)
            if (account == null || (account.isArchived && accountId != context.target.accountId)) {
                return@run FinanceError.AccountNotFound.failure()
            }
            if (account.currency != context.series.currency) return@run FinanceError.CurrencyMismatch.failure()
        }
        val categoryId = edit.categoryId
        if (categoryId != null && categories.get(categoryId)?.flow != context.target.type.entryCategoryFlow()) {
            return@run FinanceError.CategoryNotFound.failure()
        }
        val hiddenTagIds = edit.tagIds?.let { chosen ->
            tags.hiddenAmong(chosen + context.series.tagIds + context.members.flatMap { it.tagIds })
        }.orEmpty()
        planOccurrenceEdit(
            series = context.series,
            transactions = context.members,
            targetId = targetId,
            scope = scope,
            edit = edit,
            accounts = context.accounts,
            today = context.today,
            now = context.now,
            hiddenTagIds = hiddenTagIds,
        )
    }
}
