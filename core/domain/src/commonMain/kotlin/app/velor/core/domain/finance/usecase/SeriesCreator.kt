package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesDraft
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.model.failure
import app.velor.core.domain.finance.model.flatMap
import app.velor.core.domain.finance.model.mergeTagIds
import app.velor.core.domain.finance.model.success
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.TagRepository
import app.velor.core.domain.finance.rule.FirstInstallmentOutcome
import app.velor.core.domain.finance.rule.InstallmentStart
import app.velor.core.domain.finance.rule.SeriesWrite
import app.velor.core.domain.finance.rule.canSettleEntry
import app.velor.core.domain.finance.rule.entryCategoryFlow
import app.velor.core.domain.finance.rule.planInstallmentStart
import app.velor.core.domain.finance.rule.planNewSeries
import app.velor.core.domain.finance.rule.signedEntryAmount

internal class SeriesCreator(
    private val accounts: FinancialAccountRepository,
    private val categories: CategoryRepository,
    private val clock: FinanceClock,
    private val ids: IdGenerator,
    private val tags: TagRepository,
) {
    suspend fun plan(draft: SeriesDraft, stored: FinancialTransaction?): FinanceResult<SeriesWrite> {
        val flow = draft.type.entryCategoryFlow() ?: return FinanceError.InvalidSeriesLink.failure()
        if (draft.kind == SeriesKind.INSTALLMENT && draft.type != TransactionType.EXPENSE) {
            return FinanceError.InstallmentMustBeExpense.failure()
        }
        val account = accounts.get(draft.accountId)?.takeIf { !it.isArchived || it.id == stored?.accountId }
            ?: return FinanceError.AccountNotFound.failure()
        if (categories.get(draft.categoryId)?.flow != flow) return FinanceError.CategoryNotFound.failure()
        val today = clock.today()
        val installments = draft.kind == SeriesKind.INSTALLMENT
        if (draft.firstSettled && !canSettleEntry(draft.date, today, installments)) {
            return FinanceError.FutureSettlement.failure()
        }
        val now = clock.now()
        val start = if (installments) {
            planInstallmentStart(
                purchase = draft.date,
                settleFrom = account.settleInstallmentsFrom,
                closingDay = account.statementClosingDay,
                today = today,
                afterClosing = draft.afterStatementClosing,
                settled = draft.firstSettled,
                autoSettle = draft.autoSettle,
            )
        } else {
            null
        }
        val nextStatement = start?.onNextStatement == true
        val autoSettle = start?.paidByHand != true
        val storedTagIds = stored?.tagIds.orEmpty()
        val hiddenTagIds = tags.hiddenAmong(draft.tagIds + storedTagIds)
        val template = TransactionSeries(
            id = draft.id,
            kind = draft.kind,
            description = draft.description,
            accountId = draft.accountId,
            categoryId = draft.categoryId,
            tagIds = mergeTagIds(draft.tagIds, storedTagIds, hiddenTagIds),
            excludedFromTotals = draft.excludedFromTotals,
            amountCents = signedEntryAmount(draft.type, draft.amountMagnitudeCents),
            currency = account.currency,
            installments = draft.installments,
            startDate = draft.date,
            dayOfMonth = draft.date.day,
            autoSettle = autoSettle,
            createdAt = now,
            updatedAt = now,
        )
        return planNewSeries(template, today, ids, now).flatMap { planned ->
            val marked = planned.copy(
                upserts = planned.upserts.map {
                    it.copy(onNextStatement = nextStatement, autoSettle = autoSettle)
                },
            )
            marked.withFirstSettled(draft.firstSettled, start, stored).success()
        }
    }

    private fun SeriesWrite.withFirstSettled(
        settled: Boolean,
        start: InstallmentStart?,
        stored: FinancialTransaction?,
    ): SeriesWrite {
        val first = upserts.firstOrNull() ?: return this
        val onStatement = start?.outcome == FirstInstallmentOutcome.ON_STATEMENT
        val settledFirst = if (settled && !onStatement) {
            first.copy(settled = true)
        } else {
            first
        }
        val withStored = stored?.let { settledFirst.copy(id = it.id, createdAt = it.createdAt) } ?: settledFirst
        return copy(upserts = listOf(withStored) + upserts.drop(1))
    }
}
