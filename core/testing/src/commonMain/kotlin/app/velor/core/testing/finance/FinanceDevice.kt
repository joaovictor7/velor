package app.velor.core.testing.finance

import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinanceDataRepository
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.TagRepository
import app.velor.core.domain.finance.repository.LedgerReadingRepository
import app.velor.core.domain.finance.repository.SyncLocalStore
import app.velor.core.domain.finance.repository.TransactionSeriesRepository

class FinanceDevice(
    val storage: FinanceStorage,
    val store: SyncLocalStore,
    val accounts: FinancialAccountRepository,
    val categories: CategoryRepository,
    val transactions: FinancialTransactionRepository,
    val series: TransactionSeriesRepository,
    val data: FinanceDataRepository,
    val tags: TagRepository,
    val ledger: LedgerReadingRepository,
    val close: suspend () -> Unit = {},
)
