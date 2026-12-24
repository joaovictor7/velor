package app.velor.core.database

import androidx.room3.deferredTransaction
import androidx.room3.useReaderConnection
import app.velor.core.database.entity.AccountEntity
import app.velor.core.database.entity.TransactionEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.map

/** Accounts, transactions, categories and series not deleted, read in the same read transaction. */
class LedgerRows(
    val accounts: List<AccountEntity>,
    val transactions: List<TransactionEntity>,
)

/**
 * Emits [LedgerRows] on subscription and after every change to any of the tables. They come from one read
 * transaction, so a write that touches more than one is never seen half applied.
 */
fun VelorDatabase.observeLedgerRows(): Flow<LedgerRows> =
    invalidationTracker.createFlow("accounts", "transactions").conflate().map { _ ->
        useReaderConnection {
            it.deferredTransaction {
                LedgerRows(accountDao().getAll(), transactionDao().getAll())
            }
        }
    }
