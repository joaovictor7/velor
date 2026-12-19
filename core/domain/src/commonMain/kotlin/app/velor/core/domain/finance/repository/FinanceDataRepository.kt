package app.velor.core.domain.finance.repository

import app.velor.core.domain.finance.exchange.FinanceSnapshot
import app.velor.core.domain.finance.exchange.ImportDecision

/** Whole-database access for exporting and importing; the content is never logged. */
interface FinanceDataRepository {

    /** Every row, deleted ones included, read in a single read transaction so the parts agree with each other. */
    suspend fun readSnapshot(): FinanceSnapshot

    /**
     * In one write transaction: reads the snapshot, calls [decide] (pure) and writes what it returns, restoring the
     * rows it marks. Nothing is written when [decide] returns no writes or when any write fails. Returns the result of
     * [decide].
     */
    suspend fun <R> importData(decide: (FinanceSnapshot) -> ImportDecision<R>): R
}
