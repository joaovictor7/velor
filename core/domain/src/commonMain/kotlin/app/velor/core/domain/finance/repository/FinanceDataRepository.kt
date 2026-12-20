package app.velor.core.domain.finance.repository

import app.velor.core.domain.finance.exchange.FinanceSnapshot
import app.velor.core.domain.finance.exchange.ImportDecision
import app.velor.core.domain.finance.exchange.StorageOwner

/** Whole-database access for exporting and importing; the content is never logged. */
interface FinanceDataRepository {

    /**
     * Every row, deleted ones included, read in a single read transaction so the parts agree with each other;
     * [FinanceSnapshot.owner] says whose database it is.
     */
    suspend fun readSnapshot(): FinanceSnapshot

    /**
     * In one write transaction: reads the snapshot, calls [decide] (pure) and writes what it returns, restoring the
     * rows it marks. Nothing is written when [decide] returns no writes or when any write fails. Returns the result of
     * [decide], or null, without reading or writing anything, when the open database is not the one of [owner]
     * (checked inside the same hold on the database, so a user switch cannot slip in between).
     */
    suspend fun <R> importData(owner: StorageOwner, decide: (FinanceSnapshot) -> ImportDecision<R>): R?
}
