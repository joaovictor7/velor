package app.velor.core.data.database

import app.velor.core.database.VelorDatabase
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinanceStorageState
import kotlinx.coroutines.flow.StateFlow

internal class FinanceStorageImpl(
    private val databases: UserDatabaseProvider<VelorDatabase>,
) : FinanceStorage {

    override val state: StateFlow<FinanceStorageState> = databases.storageState

    override val keepsDataOnDevice = true

    override val generation: StateFlow<Long> = databases.generation

    override suspend fun retry() = databases.retry()

    override suspend fun recoverUnreadable(): Boolean = databases.recoverUnreadable()
}
