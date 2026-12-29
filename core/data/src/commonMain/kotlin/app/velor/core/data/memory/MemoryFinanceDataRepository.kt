package app.velor.core.data.memory

import app.velor.core.domain.finance.exchange.FinanceSnapshot
import app.velor.core.domain.finance.exchange.ImportDecision
import app.velor.core.domain.finance.exchange.ImportRow
import app.velor.core.domain.finance.exchange.ImportWrites
import app.velor.core.domain.finance.exchange.StorageOwner
import app.velor.core.domain.finance.exchange.StoredRecord
import app.velor.core.domain.finance.repository.FinanceDataRepository

internal class MemoryFinanceDataRepository(
    private val storage: MemoryFinanceStorage,
) : FinanceDataRepository {

    override suspend fun readSnapshot(): FinanceSnapshot = storage.read { it.toSnapshot() }

    override suspend fun <R> importData(owner: StorageOwner, decide: (FinanceSnapshot) -> ImportDecision<R>): R? =
        storage.update { data ->
            if (data.owner() !== owner) {
                data to null
            } else {
                val decision = decide(data.toSnapshot())
                data.imported(decision.writes) to decision.result
            }
        }

    private fun MemoryData.toSnapshot() = FinanceSnapshot(
        accounts = accounts.stored(),
        categories = categories.stored(),
        series = series.stored(),
        transactions = transactions.stored(),
        owner = owner(),
        tags = tags.stored(),
    )

    private fun <T> MemoryTable<T>.stored() = all.map { StoredRecord(it.value, it.deletedAt) }

    private fun MemoryData.imported(writes: ImportWrites) = copy(
        accounts = accounts.change { writes.accounts.forEach { write(it, writes) { account -> account.id } } },
        categories = categories.change { writes.categories.forEach { write(it, writes) { category -> category.id } } },
        tags = tags.change { writes.tags.forEach { write(it, writes) { tag -> tag.id } } },
        series = series.change { writes.series.forEach { write(it, writes) { series -> series.id } } },
        transactions = transactions.change {
            writes.transactions.forEach { row ->
                write(row, writes) { it.id }
                row.deletedAt?.let { softDelete(row.value.id, it) }
            }
        },
    )

    private fun <T> MemoryTableDraft<T>.write(row: ImportRow<T>, writes: ImportWrites, id: (T) -> String) {
        if (row.restore) restore(id(row.value), writes.at)
        upsert(row.value)
    }
}
