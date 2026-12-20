package app.velor.core.domain.finance.repository

import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.rule.InstallmentSettlementChange
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

interface FinancialAccountRepository {

    /** Accounts not deleted, archived ones included. */
    fun observeAll(): Flow<List<FinancialAccount>>

    suspend fun get(id: String): FinancialAccount?

    /** Writes the row but keeps it deleted if it was: only [restore] brings a deleted one back. */
    suspend fun upsert(account: FinancialAccount)

    /** Writes all accounts in one atomic operation. */
    suspend fun upsertAll(accounts: List<FinancialAccount>)

    /** Writes the account and the installments that received a payment date together, in one atomic operation. */
    suspend fun applyInstallmentSettlement(change: InstallmentSettlementChange)

    /**
     * Whether any transaction (as origin or transfer destination) or series uses the account, deleted ones
     * included: an undo can bring them back.
     */
    suspend fun hasRecords(accountId: String): Boolean

    /** Marks the account as deleted; the caller guarantees it has no transactions. */
    suspend fun delete(id: String, deletedAt: Instant)

    /** Brings a deleted account back as it was stored; does nothing if it is not deleted. */
    suspend fun restore(id: String, restoredAt: Instant)
}
