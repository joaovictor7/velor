package app.velor.core.domain.finance.repository

import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.rule.SeriesWrite
import kotlinx.coroutines.flow.Flow
import kotlinx.datetime.LocalDate

interface TransactionSeriesRepository {

    /** Series not deleted. */
    fun observeAll(): Flow<List<TransactionSeries>>

    suspend fun get(id: String): TransactionSeries?

    /**
     * Monthly series not deleted whose [TransactionSeries.endDate] is null or not before the first day of the month
     * of [today].
     */
    suspend fun getOpenMonthly(today: LocalDate): List<TransactionSeries>

    /** Applies the whole [write] (series and transactions, restorations included) in one atomic operation. */
    suspend fun apply(write: SeriesWrite)
}
