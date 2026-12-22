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
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.SeriesWrite
import app.velor.core.domain.finance.rule.inverse

data class SavedSeries(val write: SeriesWrite, val undo: SeriesWrite)

/**
 * Creates a series of installments (expense only; the total is the amount of the draft) or a monthly repetition
 * (expense or income; the amount is that of each occurrence) with everything it generates, in a single atomic
 * write. Only the first transaction can be paid by choice, and not when it falls on the statement of an account that
 * settles installments. The first installment of a purchase can be paid even when dated in the future or marked for
 * the next statement: it is paid on its own date and keeps its date and mark. A purchase
 * made [SeriesDraft.afterStatementClosing] keeps every date (31/01 gives 28/02,
 * 31/03 and so on) but marks every installment as counting on the next statement (`onNextStatement`: each one counts
 * in the month after its date and is never settled by the statement). Only the installments whose statement month already ended
 * are created paid, on their own date ([nextStatementMonthEnded]); the first one is also kept paid when it comes from
 * a saved entry that was paid. This only applies when the first installment would count in a month the statement is
 * valid for ([firstInstallmentLandsOnStatement], so a purchase in the month before the statement starts can already
 * go to it), otherwise the flag is ignored. Returns
 * [FinanceError.AccountNotFound] for a missing or archived account,
 * [FinanceError.CategoryNotFound] for a missing category or one of the other flow, [FinanceError.FutureSettlement]
 * for a paid first transaction of a monthly series dated in the future, [FinanceError.InstallmentMustBeExpense] and
 * [FinanceError.InvalidSeriesLink] for types that cannot repeat, and the validation error of the series otherwise
 * (installment count, amount too small for the count).
 */
class CreateSeriesUseCase(
    private val series: TransactionSeriesRepository,
    accounts: FinancialAccountRepository,
    categories: CategoryRepository,
    clock: FinanceClock,
    ids: IdGenerator,
) {
    private val creator = SeriesCreator(accounts, categories, clock, ids)

    suspend operator fun invoke(draft: SeriesDraft): FinanceResult<SavedSeries> =
        creator.plan(draft, stored = null).flatMap { write ->
            series.apply(write)
            SavedSeries(write, write.inverse(previousSeries = null, previousTransactions = emptyList(), at = write.at))
                .success()
        }
}
