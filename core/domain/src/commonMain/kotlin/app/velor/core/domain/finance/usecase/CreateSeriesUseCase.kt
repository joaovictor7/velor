package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialAccount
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
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.SeriesWrite
import app.velor.core.domain.finance.rule.canSettleEntry
import app.velor.core.domain.finance.rule.entryCategoryFlow
import app.velor.core.domain.finance.rule.firstInstallmentLandsOnStatement
import app.velor.core.domain.finance.rule.installmentDate
import app.velor.core.domain.finance.rule.inverse
import app.velor.core.domain.finance.rule.isOnStatement
import app.velor.core.domain.finance.rule.planNewSeries
import app.velor.core.domain.finance.rule.settledOnForEntry
import app.velor.core.domain.finance.rule.signedEntryAmount
import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearMonth

data class SavedSeries(val write: SeriesWrite, val undo: SeriesWrite)

/**
 * Creates a series of installments (expense only; the total is the amount of the draft) or a monthly repetition
 * (expense or income; the amount is that of each occurrence) with everything it generates, in a single atomic
 * write. Only the first transaction can be paid, and not when it falls on the statement of an account that settles
 * installments. A purchase made [SeriesDraft.afterStatementClosing] starts the installments in the next month, keeping
 * the day of the purchase ([SeriesDraft.date] 31/01 gives 28/02, 31/03 and so on), and its first installment is never
 * created paid; this only applies when that first installment falls in a month the statement is valid for
 * ([firstInstallmentLandsOnStatement], so a purchase in the month before the statement starts can already go to it),
 * otherwise the flag is ignored. Returns [FinanceError.AccountNotFound] for a missing or archived account,
 * [FinanceError.CategoryNotFound] for a missing category or one of the other flow, [FinanceError.FutureSettlement]
 * for a paid first transaction dated in the future, [FinanceError.InstallmentMustBeExpense] and
 * [FinanceError.InvalidSeriesLink] for types that cannot repeat, and the validation error of the series otherwise
 * (installment count, amount too small for the count).
 */
class CreateSeriesUseCase(
    private val series: TransactionSeriesRepository,
    private val accounts: FinancialAccountRepository,
    private val categories: CategoryRepository,
    private val clock: FinanceClock,
    private val ids: IdGenerator,
) {
    suspend operator fun invoke(draft: SeriesDraft): FinanceResult<SavedSeries> {
        val flow = draft.type.entryCategoryFlow() ?: return FinanceError.InvalidSeriesLink.failure()
        if (draft.kind == SeriesKind.INSTALLMENT && draft.type != TransactionType.EXPENSE) {
            return FinanceError.InstallmentMustBeExpense.failure()
        }
        val account = accounts.get(draft.accountId)?.takeIf { !it.isArchived }
            ?: return FinanceError.AccountNotFound.failure()
        if (categories.get(draft.categoryId)?.flow != flow) return FinanceError.CategoryNotFound.failure()
        val today = clock.today()
        if (draft.firstSettled && !canSettleEntry(draft.date, today)) return FinanceError.FutureSettlement.failure()
        val now = clock.now()
        val afterClosing = draft.kind == SeriesKind.INSTALLMENT && draft.afterStatementClosing &&
            firstInstallmentLandsOnStatement(account.settleInstallmentsFrom, draft.date, afterClosing = true)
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
            startDate = if (afterClosing) installmentDate(draft.date, 1, afterClosing = true) else draft.date,
            dayOfMonth = draft.date.day,
            createdAt = now,
            updatedAt = now,
        )
        return planNewSeries(template, today, ids, now).flatMap { planned ->
            val write = planned.withFirstSettled(draft.firstSettled && !afterClosing, account, today)
            series.apply(write)
            SavedSeries(write, write.inverse(previousSeries = null, previousTransactions = emptyList(), at = now))
                .success()
        }
    }

    private fun SeriesWrite.withFirstSettled(
        settled: Boolean,
        account: FinancialAccount,
        today: LocalDate,
    ): SeriesWrite {
        val first = upserts.firstOrNull() ?: return this
        if (!settled || isOnStatement(first, account, today.yearMonth)) return this
        val paid = first.copy(settledOn = settledOnForEntry(true, first.date, today, null))
        return copy(upserts = listOf(paid) + upserts.drop(1))
    }
}
