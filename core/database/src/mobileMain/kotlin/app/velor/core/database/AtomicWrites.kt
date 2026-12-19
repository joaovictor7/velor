package app.velor.core.database

import androidx.room3.immediateTransaction
import androidx.room3.useWriterConnection
import app.velor.core.database.entity.AccountEntity
import app.velor.core.database.entity.TransactionEntity
import app.velor.core.database.entity.TransactionSeriesEntity

/**
 * One write that touches the series and its transactions together. [series] null leaves the series untouched;
 * with [deleteSeries] the series is marked as deleted at [at] instead of written, and with [restoreSeries] its
 * deleted mark is cleared before it is written. [restoredTransactionIds] are brought back before the [upserts].
 */
class SeriesChange(
    val series: TransactionSeriesEntity?,
    val deleteSeries: Boolean = false,
    val restoreSeries: Boolean = false,
    val upserts: List<TransactionEntity> = emptyList(),
    val deletedTransactionIds: Set<String> = emptySet(),
    val restoredTransactionIds: Set<String> = emptySet(),
    val at: Long,
)

/** Applies every part of [change] in one transaction: if any part fails, none is kept. */
suspend fun VelorDatabase.applySeriesChange(change: SeriesChange) {
    useWriterConnection {
        it.immediateTransaction {
            val series = change.series
            if (series != null) {
                if (change.deleteSeries) {
                    transactionSeriesDao().softDelete(series.id, change.at)
                } else {
                    if (change.restoreSeries) transactionSeriesDao().restore(series.id, change.at)
                    transactionSeriesDao().upsert(series)
                }
            }
            change.restoredTransactionIds.forEach { id -> transactionDao().restore(id, change.at) }
            transactionDao().upsertAll(change.upserts)
            change.deletedTransactionIds.forEach { id -> transactionDao().softDelete(id, change.at) }
        }
    }
}

/**
 * In one transaction, reads the monthly series not deleted and the months they already have (deleted transactions
 * included), asks [missingFor] for what each lacks and inserts it, ignoring ids that exist. Returns how many rows
 * were inserted. [missingFor] is pure: it never touches the database.
 */
suspend fun VelorDatabase.completeMonthlyOccurrences(
    missingFor: (series: TransactionSeriesEntity, existingMonths: Set<String>) -> List<TransactionEntity>,
): Int {
    var inserted = 0
    useWriterConnection {
        it.immediateTransaction {
            val months = transactionDao().monthlyOccurrenceMonths()
                .groupBy({ row -> row.seriesId }, { row -> row.month })
            val missing = transactionSeriesDao().getMonthly().flatMap { series ->
                missingFor(series, months[series.id].orEmpty().toSet())
            }
            inserted = transactionDao().insertMissing(missing)
        }
    }
    return inserted
}

/** Writes the account and the installments that received a payment date in one transaction. */
suspend fun VelorDatabase.applyInstallmentSettlement(account: AccountEntity, installments: List<TransactionEntity>) {
    useWriterConnection {
        it.immediateTransaction {
            accountDao().upsert(account)
            transactionDao().upsertAll(installments)
        }
    }
}
