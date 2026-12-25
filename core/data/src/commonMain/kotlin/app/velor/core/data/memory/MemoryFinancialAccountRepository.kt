package app.velor.core.data.memory

import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.rule.InstallmentSettlementChange
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Instant

internal class MemoryFinancialAccountRepository(
    private val storage: MemoryFinanceStorage,
) : FinancialAccountRepository {

    override fun observeAll(): Flow<List<FinancialAccount>> = storage.observe { it.accounts }.map { it.live }

    override suspend fun get(id: String): FinancialAccount? = storage.read { it.accounts.get(id) }

    override suspend fun upsert(account: FinancialAccount) = write { upsert(account) }

    override suspend fun applyInstallmentSettlement(change: InstallmentSettlementChange) = storage.write { data ->
        data.copy(
            accounts = data.accounts.change { upsert(change.account) },
            transactions = data.transactions.change { change.settledInstallments.forEach { upsert(it) } },
        )
    }

    override suspend fun hasRecords(accountId: String): Boolean = storage.read { data ->
        data.transactions.values.any { it.value.accountId == accountId || it.value.counterAccountId == accountId } ||
            data.series.values.any { it.value.accountId == accountId }
    }

    override suspend fun delete(id: String, deletedAt: Instant) = write { softDelete(id, deletedAt) }

    override suspend fun restore(id: String, restoredAt: Instant) = write { restore(id, restoredAt) }

    private suspend fun write(change: MemoryTableDraft<FinancialAccount>.() -> Unit) =
        storage.write { it.copy(accounts = it.accounts.change(change)) }
}
