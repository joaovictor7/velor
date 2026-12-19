package app.velor.core.domain.finance.repository

import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.rule.SeriesWrite
import kotlinx.coroutines.flow.Flow

interface TransactionSeriesRepository {

    /** Series not deleted. */
    fun observeAll(): Flow<List<TransactionSeries>>

    suspend fun get(id: String): TransactionSeries?

    /** Monthly series not deleted, ended ones included: they may still lack occurrences up to their end. */
    suspend fun getMonthly(): List<TransactionSeries>

    /** Applies the whole [write] (series and transactions, restorations included) in one atomic operation. */
    suspend fun apply(write: SeriesWrite)
}
