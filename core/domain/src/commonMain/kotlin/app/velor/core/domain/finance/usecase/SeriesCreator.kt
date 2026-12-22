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
import app.velor.core.domain.finance.model.success
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.provider.IdGenerator
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.rule.FirstInstallmentOutcome
import app.velor.core.domain.finance.rule.InstallmentStart
import app.velor.core.domain.finance.rule.SeriesWrite
import app.velor.core.domain.finance.rule.canSettleEntry
import app.velor.core.domain.finance.rule.entryCategoryFlow
import app.velor.core.domain.finance.rule.nextStatementMonthEnded
import app.velor.core.domain.finance.rule.paymentDateOnOwnDate
import app.velor.core.domain.finance.rule.planInstallmentStart
import app.velor.core.domain.finance.rule.planNewSeries
import app.velor.core.domain.finance.rule.settledOnForEntry
import app.velor.core.domain.finance.rule.signedEntryAmount
import kotlinx.datetime.LocalDate

internal class SeriesCreator(
    private val accounts: FinancialAccountRepository,
    private val categories: CategoryRepository,
    private val clock: FinanceClock,
    private val ids: IdGenerator,
) {
    /**
     * The write that creates [draft]. With [stored], that saved entry becomes the first transaction: same id and
     * creation time, and its payment date is kept when the first one is paid. Nothing is written here.
     */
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
                count = draft.installments,
                settleFrom = account.settleInstallmentsFrom,
                closingDay = account.statementClosingDay,
                today = today,
                afterClosing = draft.afterStatementClosing,
                settled = draft.firstSettled,
            )
        } else {
            null
        }
        val nextStatement = start?.onNextStatement == true
        val template = TransactionSeries(
            id = draft.id,
            kind = draft.kind,
            description = draft.description,
            accountId = draft.accountId,
            categoryId = draft.categoryId,
            excludedFromTotals = draft.excludedFromTotals,
            amountCents = signedEntryAmount(draft.type, draft.amountMagnitudeCents),
            currency = account.currency,
            installments = draft.installments,
            startDate = draft.date,
            dayOfMonth = draft.date.day,
            createdAt = now,
            updatedAt = now,
        )
        return planNewSeries(template, today, ids, now).flatMap { planned ->
            val marked = if (nextStatement) {
                planned.copy(
                    upserts = planned.upserts.map {
                        it.copy(
                            onNextStatement = true,
                            settledOn = paymentDateOnOwnDate(it.date)
                                .takeIf { date -> nextStatementMonthEnded(date, today) },
                        )
                    },
                )
            } else {
                planned
            }
            marked.withFirstSettled(draft.firstSettled, start, today, stored).success()
        }
    }

    private fun SeriesWrite.withFirstSettled(
        settled: Boolean,
        start: InstallmentStart?,
        today: LocalDate,
        stored: FinancialTransaction?,
    ): SeriesWrite {
        val first = upserts.firstOrNull() ?: return this
        val onStatement = start?.outcome == FirstInstallmentOutcome.ON_STATEMENT
        val settledFirst = if (settled && !onStatement) {
            first.copy(settledOn = settledOnForEntry(true, first.date, today, stored, first.isInstallment))
        } else {
            first
        }
        val withStored = stored?.let { settledFirst.copy(id = it.id, createdAt = it.createdAt) } ?: settledFirst
        return copy(upserts = listOf(withStored) + upserts.drop(1))
    }
}
