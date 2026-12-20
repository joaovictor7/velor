package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.failure
import app.velor.core.domain.finance.model.success
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.SeriesWrite
import app.velor.core.domain.finance.rule.inverse
import kotlinx.coroutines.flow.first
import kotlin.time.Instant
import kotlinx.datetime.LocalDate

internal class SeriesChangeContext(
    val target: FinancialTransaction,
    val series: TransactionSeries,
    val members: List<FinancialTransaction>,
    val accounts: List<FinancialAccount>,
    val today: LocalDate,
    val now: Instant,
)

internal class SeriesChangeRunner(
    private val series: TransactionSeriesRepository,
    private val transactions: FinancialTransactionRepository,
    private val accounts: FinancialAccountRepository,
    private val clock: FinanceClock,
) {
    suspend fun run(
        targetId: String,
        plan: suspend (SeriesChangeContext) -> FinanceResult<SeriesWrite>,
    ): FinanceResult<SavedSeries> = series.exclusively { planAndApply(targetId, plan) }

    private suspend fun planAndApply(
        targetId: String,
        plan: suspend (SeriesChangeContext) -> FinanceResult<SeriesWrite>,
    ): FinanceResult<SavedSeries> {
        val target = transactions.get(targetId) ?: return FinanceError.TransactionNotFound.failure()
        val seriesId = target.seriesId ?: return FinanceError.NotEditableTransaction.failure()
        val stored = series.get(seriesId) ?: return FinanceError.TransactionNotFound.failure()
        if (transactions.hasUnreadableInSeries(seriesId)) return FinanceError.UnreadableRecords.failure()
        val members = transactions.getBySeries(seriesId)
        val context = SeriesChangeContext(
            target = target,
            series = stored,
            members = members,
            accounts = accounts.observeAll().first(),
            today = clock.today(),
            now = clock.now(),
        )
        return when (val result = plan(context)) {
            is FinanceResult.Failure -> result
            is FinanceResult.Success -> {
                series.apply(result.value)
                SavedSeries(result.value, result.value.inverse(stored, members, context.now)).success()
            }
        }
    }
}
