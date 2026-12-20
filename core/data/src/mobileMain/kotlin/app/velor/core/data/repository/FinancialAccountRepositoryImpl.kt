package app.velor.core.data.repository

import app.velor.core.data.database.UserDatabaseProvider
import app.velor.core.data.database.observe
import app.velor.core.data.database.use
import app.velor.core.data.mapper.toDomain
import app.velor.core.data.mapper.readableOrNull
import app.velor.core.data.mapper.readableOrSkipped
import app.velor.core.data.mapper.toEntity
import app.velor.core.database.VelorDatabase
import app.velor.core.database.applyInstallmentSettlement
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.rule.InstallmentSettlementChange
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Instant

internal class FinancialAccountRepositoryImpl(
    private val databases: UserDatabaseProvider<VelorDatabase>,
) : FinancialAccountRepository {

    override fun observeAll(): Flow<List<FinancialAccount>> =
        databases.observe { db ->
            db.accountDao().observeAll().map { list -> list.readableOrSkipped { it.toDomain() } }
        }

    override suspend fun get(id: String): FinancialAccount? =
        databases.use { db -> db.accountDao().get(id).readableOrNull { it.toDomain() } }

    override suspend fun upsert(account: FinancialAccount) =
        databases.use { it.accountDao().upsert(account.toEntity()) }

    override suspend fun applyInstallmentSettlement(change: InstallmentSettlementChange) = databases.use { db ->
        db.applyInstallmentSettlement(change.account.toEntity(), change.settledInstallments.map { it.toEntity() })
    }

    override suspend fun hasRecords(accountId: String): Boolean = databases.use {
        it.transactionDao().hasAnyRecord(accountId) || it.transactionSeriesDao().hasAnyOnAccount(accountId)
    }

    override suspend fun delete(id: String, deletedAt: Instant) =
        databases.use { it.accountDao().softDelete(id, deletedAt.toEpochMilliseconds()) }

    override suspend fun restore(id: String, restoredAt: Instant) =
        databases.use { it.accountDao().restore(id, restoredAt.toEpochMilliseconds()) }
}
