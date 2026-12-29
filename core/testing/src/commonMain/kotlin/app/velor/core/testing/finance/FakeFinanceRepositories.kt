package app.velor.core.testing.finance

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.InstitutionCatalog
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.repository.TagRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.InstallmentSettlementChange
import app.velor.core.domain.finance.rule.SeriesWrite
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.YearMonth
import kotlin.time.Instant

/** In-memory accounts: deleted rows are hidden and only restore brings them back, as in the real repository. */
class FakeFinancialAccountRepository(
    initial: List<FinancialAccount> = emptyList(),
    private val transactions: FakeFinancialTransactionRepository? = null,
    private val series: FakeTransactionSeriesRepository? = null,
) : FinancialAccountRepository {
    private data class Snapshot(val rows: Map<String, FinancialAccount>, val deleted: Set<String>) {
        val visible get() = rows.values.filter { it.id !in deleted }
    }

    private val snapshot = MutableStateFlow(Snapshot(initial.associateBy { it.id }, emptySet()))

    /** When set, every write throws it, to exercise the error paths. */
    var failure: Throwable? = null

    val stored: List<FinancialAccount> get() = snapshot.value.visible

    override fun observeAll(): Flow<List<FinancialAccount>> = snapshot.map { it.visible }

    override suspend fun get(id: String) = snapshot.value.let { it.rows[id]?.takeIf { _ -> id !in it.deleted } }

    override suspend fun upsert(account: FinancialAccount) {
        failure?.let { throw it }
        snapshot.update { it.copy(rows = it.rows + (account.id to account)) }
    }

    override suspend fun applyInstallmentSettlement(change: InstallmentSettlementChange) {
        failure?.let { throw it }
        snapshot.update { it.copy(rows = it.rows + (change.account.id to change.account)) }
        settledInstallments += change.settledInstallments
    }

    override suspend fun hasRecords(accountId: String) =
        transactions?.everUsed(accountId) == true || series?.everUsed(accountId) == true

    /** Installments marked as paid through [applyInstallmentSettlement]. */
    val settledInstallments = mutableListOf<FinancialTransaction>()

    override suspend fun delete(id: String, deletedAt: Instant) {
        failure?.let { throw it }
        snapshot.update { it.copy(deleted = it.deleted + id) }
    }

    override suspend fun restore(id: String, restoredAt: Instant) {
        failure?.let { throw it }
        snapshot.update { it.copy(deleted = it.deleted - id) }
    }
}

/** In-memory transactions with the contract of the real repository. */
class FakeFinancialTransactionRepository(initial: List<FinancialTransaction> = emptyList()) :
    FinancialTransactionRepository {
    private data class Snapshot(val rows: Map<String, FinancialTransaction>, val deleted: Set<String>) {
        val visible get() = rows.values.filter { it.id !in deleted }
    }

    private val snapshot = MutableStateFlow(Snapshot(initial.associateBy { it.id }, emptySet()))

    /** When set, every write throws it, to exercise the error paths. */
    var failure: Throwable? = null

    val deletedIds: Set<String> get() = snapshot.value.deleted

    val stored: List<FinancialTransaction> get() = snapshot.value.visible

    fun occurrenceMonthsBySeries(): Map<String, Set<YearMonth>> = snapshot.value.rows.values
        .filter { it.seriesId != null && it.occurrenceMonth != null }
        .groupBy({ it.seriesId!! }, { it.occurrenceMonth!! })
        .mapValues { it.value.toSet() }

    override fun observeAll(): Flow<List<FinancialTransaction>> = snapshot.map { it.visible }

    override suspend fun getByAccount(accountId: String) =
        stored.filter { it.accountId == accountId || it.counterAccountId == accountId }

    override suspend fun get(id: String) = snapshot.value.let { it.rows[id]?.takeIf { _ -> id !in it.deleted } }

    override suspend fun lastUsedAccountId(among: Set<String>) = stored
        .filter { it.type != TransactionType.ADJUSTMENT && it.seriesId == null && it.accountId in among }
        .maxByOrNull { it.createdAt }?.accountId

    override suspend fun getBySeries(seriesId: String) = stored.filter { it.seriesId == seriesId }

    internal fun everUsed(accountId: String) =
        snapshot.value.rows.values.any { it.accountId == accountId || it.counterAccountId == accountId }

    override suspend fun hasTransactions(accountId: String) =
        stored.any { it.accountId == accountId || it.counterAccountId == accountId }

    override suspend fun countByCategory(categoryId: String) = stored.count { it.categoryId == categoryId }

    override suspend fun countByTag(tagId: String) = stored.count { tagId in it.tagIds }

    override suspend fun upsert(transaction: FinancialTransaction) {
        failure?.let { throw it }
        snapshot.update { it.copy(rows = it.rows + (transaction.id to transaction)) }
    }

    internal fun upsertAll(transactions: List<FinancialTransaction>) {
        failure?.let { throw it }
        snapshot.update { it.copy(rows = it.rows + transactions.associateBy { t -> t.id }) }
    }

    internal fun insertMissing(transactions: List<FinancialTransaction>) {
        failure?.let { throw it }
        snapshot.update { it.copy(rows = it.rows + transactions.filter { t -> t.id !in it.rows }.associateBy { t -> t.id }) }
    }

    override suspend fun delete(id: String, deletedAt: Instant) {
        failure?.let { throw it }
        snapshot.update { it.copy(deleted = it.deleted + id) }
    }

    override suspend fun restore(id: String, restoredAt: Instant) {
        failure?.let { throw it }
        snapshot.update { it.copy(deleted = it.deleted - id) }
    }
}

/** Catalog of institutions that tests switch between unavailable and a list. */
class FakeInstitutionRepository(
    initial: InstitutionCatalog = InstitutionCatalog.Unavailable,
) : InstitutionRepository {
    val catalog = MutableStateFlow(initial)

    override fun observeCatalog(): Flow<InstitutionCatalog> = catalog
}

/**
 * In-memory series: [apply] writes the series of the change and drops it when the change deletes it. With
 * [transactions], the upserts, deletions and restorations of the change are applied to them too.
 */
class FakeTransactionSeriesRepository(
    initial: List<TransactionSeries> = emptyList(),
    private val transactions: FakeFinancialTransactionRepository? = null,
) : TransactionSeriesRepository {
    private val rows = MutableStateFlow(initial)
    private val lock = Mutex()
    private val everUsedAccountIds = initial.mapTo(mutableSetOf()) { it.accountId }

    internal fun everUsed(accountId: String) = accountId in everUsedAccountIds

    /** When set, every write throws it, to exercise the error paths. */
    var failure: Throwable? = null

    val applied = mutableListOf<SeriesWrite>()

    val stored: List<TransactionSeries> get() = rows.value

    override fun observeAll(): Flow<List<TransactionSeries>> = rows

    override suspend fun get(id: String) = rows.value.firstOrNull { it.id == id }

    override suspend fun completeMonthly(
        missingFor: (series: TransactionSeries, existingMonths: Set<YearMonth>) -> List<FinancialTransaction>,
    ) {
        failure?.let { throw it }
        val repository = transactions ?: return
        lock.withLock {
            val months = repository.occurrenceMonthsBySeries()
            val missing = rows.value.filter { it.kind.isRecurring }
                .flatMap { missingFor(it, months[it.id].orEmpty()) }
            repository.insertMissing(missing)
        }
    }

    override suspend fun <T> exclusively(block: suspend () -> T): T = lock.withLock { block() }

    override suspend fun apply(write: SeriesWrite) {
        failure?.let { throw it }
        applied += write
        write.series?.let { everUsedAccountIds += it.accountId }
        transactions?.let { repository ->
            write.restoredTransactionIds.forEach { repository.restore(it, write.at) }
            repository.upsertAll(write.upserts)
            write.deletedTransactionIds.forEach { repository.delete(it, write.at) }
        }
        val series = write.series ?: return
        rows.update { list ->
            val others = list.filterNot { it.id == series.id }
            if (write.deleteSeries) others else others + series
        }
    }
}

/** In-memory categories: deleted rows are hidden and only restore brings them back, as in the real repository. */
class FakeCategoryRepository(initial: List<Category> = emptyList()) : CategoryRepository {
    private data class Snapshot(val rows: Map<String, Category>, val deleted: Set<String>) {
        val visible get() = rows.values.filter { it.id !in deleted }
    }

    private val snapshot = MutableStateFlow(Snapshot(initial.associateBy { it.id }, emptySet()))

    /** When set, every write throws it, to exercise the error paths. */
    var failure: Throwable? = null

    val stored: List<Category> get() = snapshot.value.visible

    override fun observeAll(): Flow<List<Category>> = snapshot.map { it.visible }

    override suspend fun get(id: String) = snapshot.value.let { it.rows[id]?.takeIf { _ -> id !in it.deleted } }

    override suspend fun upsert(category: Category) {
        failure?.let { throw it }
        snapshot.update { it.copy(rows = it.rows + (category.id to category)) }
    }

    override suspend fun insertMissing(categories: List<Category>) {
        failure?.let { throw it }
        snapshot.update {
            it.copy(rows = it.rows + categories.filter { c -> c.id !in it.rows }.associateBy { c -> c.id })
        }
    }

    override suspend fun delete(id: String, deletedAt: Instant) {
        failure?.let { throw it }
        snapshot.update { it.copy(deleted = it.deleted + id) }
    }

    override suspend fun restore(id: String, restoredAt: Instant) {
        failure?.let { throw it }
        snapshot.update { it.copy(deleted = it.deleted - id) }
    }
}

class FakeTagRepository(initial: List<Tag> = emptyList()) : TagRepository {
    private data class Snapshot(val rows: Map<String, Tag>, val deleted: Set<String>) {
        val visible get() = rows.values.filter { it.id !in deleted }
    }

    private val snapshot = MutableStateFlow(Snapshot(initial.associateBy { it.id }, emptySet()))

    var failure: Throwable? = null

    val stored: List<Tag> get() = snapshot.value.visible

    override fun observeAll(): Flow<List<Tag>> = snapshot.map { it.visible }

    override suspend fun get(id: String) = snapshot.value.let { it.rows[id]?.takeIf { _ -> id !in it.deleted } }

    override suspend fun upsert(tag: Tag) {
        failure?.let { throw it }
        snapshot.update { it.copy(rows = it.rows + (tag.id to tag)) }
    }

    override suspend fun delete(id: String, deletedAt: Instant) {
        failure?.let { throw it }
        snapshot.update { it.copy(deleted = it.deleted + id) }
    }

    override suspend fun restore(id: String, restoredAt: Instant) {
        failure?.let { throw it }
        snapshot.update { it.copy(deleted = it.deleted - id) }
    }
}
