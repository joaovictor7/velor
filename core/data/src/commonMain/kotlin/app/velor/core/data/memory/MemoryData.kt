package app.velor.core.data.memory

import app.velor.core.domain.finance.exchange.StorageOwner
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.sync.SyncState
import kotlin.time.Instant

internal fun Instant.toStoredPrecision() = Instant.fromEpochMilliseconds(toEpochMilliseconds())

private val accountRows = MemoryRowType<FinancialAccount>(
    id = { it.id },
    createdAt = { it.createdAt },
    stored = {
        it.copy(
            archivedAt = it.archivedAt?.toStoredPrecision(),
            createdAt = it.createdAt.toStoredPrecision(),
            updatedAt = it.updatedAt.toStoredPrecision(),
        )
    },
    touched = { account, at -> account.copy(updatedAt = at) },
)

private val categoryRows = MemoryRowType<Category>(
    id = { it.id },
    createdAt = { it.createdAt },
    stored = {
        it.copy(createdAt = it.createdAt.toStoredPrecision(), updatedAt = it.updatedAt.toStoredPrecision())
    },
    touched = { category, at -> category.copy(updatedAt = at) },
)

private val tagRows = MemoryRowType<Tag>(
    id = { it.id },
    createdAt = { it.createdAt },
    stored = {
        it.copy(createdAt = it.createdAt.toStoredPrecision(), updatedAt = it.updatedAt.toStoredPrecision())
    },
    touched = { tag, at -> tag.copy(updatedAt = at) },
)

private val seriesRows = MemoryRowType<TransactionSeries>(
    id = { it.id },
    createdAt = { it.createdAt },
    stored = {
        it.copy(createdAt = it.createdAt.toStoredPrecision(), updatedAt = it.updatedAt.toStoredPrecision())
    },
    touched = { series, at -> series.copy(updatedAt = at) },
)

private val transactionRows = MemoryRowType<FinancialTransaction>(
    id = { it.id },
    createdAt = { it.createdAt },
    stored = {
        it.copy(createdAt = it.createdAt.toStoredPrecision(), updatedAt = it.updatedAt.toStoredPrecision())
    },
    touched = { transaction, at -> transaction.copy(updatedAt = at) },
    liveOrder = compareBy<FinancialTransaction> { it.date }.thenBy { it.createdAt }.thenBy { it.id },
)

internal data class MemoryData(
    val userId: String? = null,
    val accounts: MemoryTable<FinancialAccount> = MemoryTable(accountRows),
    val categories: MemoryTable<Category> = MemoryTable(categoryRows),
    val tags: MemoryTable<Tag> = MemoryTable(tagRows),
    val series: MemoryTable<TransactionSeries> = MemoryTable(seriesRows),
    val transactions: MemoryTable<FinancialTransaction> = MemoryTable(transactionRows),
    val sync: SyncState = SyncState(),
    private val sessionOwner: StorageOwner? = userId?.let(::StorageOwner),
) {
    fun owner() = checkNotNull(sessionOwner)
}
