package app.velor.core.domain.finance.repository

import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.rule.SeriesWrite
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.YearMonth

interface TransactionSeriesRepository {

    /** Series not deleted. */
    fun observeAll(): Flow<List<TransactionSeries>>

    suspend fun get(id: String): TransactionSeries?

    /**
     * In one atomic operation, for each recurring series not deleted (ended ones included: they may still lack
     * occurrences up to their end): calls [missingFor] with the series as stored now and the months it already has,
     * deleted transactions included, and inserts what it returns, ignoring ids that exist. [missingFor] is pure.
     */
    suspend fun completeMonthly(
        missingFor: (series: TransactionSeries, existingMonths: Set<YearMonth>) -> List<FinancialTransaction>,
    )

    /**
     * Runs [block] while [completeMonthly] and other [exclusively] blocks wait, so a change planned from a reading of
     * the series is applied to the same data it was planned on. [apply] inside [block] does not wait.
     */
    suspend fun <T> exclusively(block: suspend () -> T): T

    /** Applies the whole [write] (series and transactions, restorations included) in one atomic operation. */
    suspend fun apply(write: SeriesWrite)
}
