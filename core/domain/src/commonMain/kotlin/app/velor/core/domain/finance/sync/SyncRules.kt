package app.velor.core.domain.finance.sync

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.model.TransactionSeries

fun SyncRecord<Category>.isCategoryNeverEdited() =
    deletedAt == null && value.systemKey != null && value.createdAt == value.updatedAt

fun SyncRecord<FinancialTransaction>.isOccurrenceNeverEdited() =
    deletedAt == null && value.isNeverEditedOccurrence

fun joinServerPage(snapshot: SyncSnapshot, page: SyncPage): ServerDecision<Boolean> {
    val categories = join(page.categories, snapshot.categories, { it.id }, { it.isCategoryNeverEdited() })
    val tags = join(page.tags, snapshot.tags, { it.id }, { false })
    val accounts = join(page.accounts, snapshot.accounts, { it.id }, { false })
    val series = join(page.series, snapshot.series, { it.id }, { false })
    val transactions =
        join(page.transactions, snapshot.transactions, { it.id }, { it.isOccurrenceNeverEdited() })
    val writes = ServerWrites(
        categories = categories.writes,
        tags = tags.writes,
        accounts = accounts.writes,
        series = series.writes,
        transactions = transactions.writes,
        cursor = page.nextCursor,
    )
    val hasNews = listOf(categories, tags, accounts, series, transactions).any { it.hasNews }
    return ServerDecision(writes, hasNews)
}

private class Joined<T>(val writes: List<ServerRecord<T>>, val hasNews: Boolean)

private fun <T> join(
    server: List<ServerRecord<T>>,
    local: List<SyncRecord<T>>,
    idOf: (T) -> String,
    neverEdited: (SyncRecord<T>) -> Boolean,
): Joined<T> {
    val byId = local.associateBy { idOf(it.value) }
    val writes = server.filter { incoming ->
        val id = idOf(incoming.value)
        val current = byId[id]
        when {
            current == null || neverEdited(current) -> true
            !current.isPending -> incoming.version >= current.version
            incoming.deletedAt == null -> false
            else -> current.deletedAt != null || current.version != incoming.version
        }
    }
    val hasNews = writes.any { incoming ->
        val current = byId[idOf(incoming.value)]
        when {
            neverEdited(SyncRecord(incoming.value, incoming.deletedAt, incoming.version, 0)) -> false
            current == null -> incoming.deletedAt == null
            current.deletedAt != null && incoming.deletedAt != null -> false
            else -> incoming.version > current.version
        }
    }
    return Joined(writes, hasNews)
}

internal fun List<SyncPage>.merged() = SyncPage(
    categories = latestById({ it.categories }, { it.id }),
    tags = latestById({ it.tags }, { it.id }),
    accounts = latestById({ it.accounts }, { it.id }),
    series = latestById({ it.series }, { it.id }),
    transactions = latestById({ it.transactions }, { it.id }),
    preferences = asReversed().firstNotNullOfOrNull { it.preferences },
    nextCursor = last().nextCursor,
    hasMore = false,
)

private fun <T> List<SyncPage>.latestById(
    rows: (SyncPage) -> List<ServerRecord<T>>,
    idOf: (T) -> String,
) = flatMap(rows).associateBy { idOf(it.value) }.values.toList()

fun SyncPage.ids() = SyncIds(
    categories = categories.mapTo(HashSet()) { it.value.id },
    tags = tags.mapTo(HashSet()) { it.value.id },
    accounts = accounts.mapTo(HashSet()) { it.value.id },
    series = series.mapTo(HashSet()) { it.value.id },
    transactions = transactions.mapTo(HashSet()) { it.value.id },
)

internal const val MAX_BATCH_ITEMS = 500
internal const val MAX_BATCH_BYTES = 900_000
private const val UTF8_WORST = 3
private const val BASE_BYTES = 700

internal fun SyncRecord<Category>.categoryBytes() =
    BASE_BYTES + UTF8_WORST * (value.id.length + value.name.length + value.sigla.length + (value.icon?.length ?: 0))

internal fun SyncRecord<Tag>.tagBytes() = BASE_BYTES + UTF8_WORST * (value.id.length + value.name.length)

internal fun SyncRecord<FinancialAccount>.accountBytes() =
    BASE_BYTES + UTF8_WORST * (value.id.length + value.name.length + value.sigla.length)

internal fun SyncRecord<TransactionSeries>.seriesBytes() =
    BASE_BYTES + UTF8_WORST *
        (value.id.length + value.description.length + value.accountId.length + value.tagIds.sumOf { it.length })

internal fun SyncRecord<FinancialTransaction>.transactionBytes() =
    BASE_BYTES + UTF8_WORST *
        (value.id.length + value.description.length + value.accountId.length + value.tagIds.sumOf { it.length })

/** The part of a pending batch that goes in one request, and how to read the answer. */
internal class SyncPlan(val push: SyncPush, val items: List<PlannedItem>)

internal class PlannedItem(val table: SyncTable, val id: String?, val pendingChange: Long)

internal fun planBatch(batch: PendingBatch, preference: PreferenceState?, pullCursor: String?): SyncPlan {
    val sizes = batch.categories.map { it.categoryBytes() } + batch.tags.map { it.tagBytes() } +
        batch.accounts.map { it.accountBytes() } + batch.series.map { it.seriesBytes() } +
        batch.transactions.map { it.transactionBytes() }
    var total = 0
    var take = 0
    for (size in sizes) {
        if (take > 0 && total + size > MAX_BATCH_BYTES) break
        total += size
        take++
    }
    val categories = batch.categories.take(take)
    val tags = batch.tags.take(take - categories.size)
    val accounts = batch.accounts.take(take - categories.size - tags.size)
    val series = batch.series.take(take - categories.size - tags.size - accounts.size)
    val transactions = batch.transactions.take(take - categories.size - tags.size - accounts.size - series.size)
    val items = categories.map { PlannedItem(SyncTable.CATEGORY, it.value.id, it.pendingChange) } +
        tags.map { PlannedItem(SyncTable.TAG, it.value.id, it.pendingChange) } +
        accounts.map { PlannedItem(SyncTable.ACCOUNT, it.value.id, it.pendingChange) } +
        series.map { PlannedItem(SyncTable.SERIES, it.value.id, it.pendingChange) } +
        transactions.map { PlannedItem(SyncTable.TRANSACTION, it.value.id, it.pendingChange) } +
        listOfNotNull(preference?.let { PlannedItem(SyncTable.PREFERENCES, null, it.pendingChange) })
    val push = SyncPush(
        categories = categories.map {
            SyncChange(it.value, it.deletedAt, it.baseVersion(), it.isNeverSynced() && it.isCategoryNeverEdited())
        },
        tags = tags.map { SyncChange(it.value, it.deletedAt, it.baseVersion(), false) },
        accounts = accounts.map { SyncChange(it.value, it.deletedAt, it.baseVersion(), false) },
        series = series.map { SyncChange(it.value, it.deletedAt, it.baseVersion(), false) },
        transactions = transactions.map {
            SyncChange(it.value, it.deletedAt, it.baseVersion(), it.isNeverSynced() && it.isOccurrenceNeverEdited())
        },
        preferences = preference?.let { PreferenceChange(it.currency, it.updatedAt, it.version.takeIf { v -> v > 0 }) },
        pullCursor = pullCursor,
    )
    return SyncPlan(push, items)
}

private fun SyncRecord<*>.isNeverSynced() = version == 0L

private fun SyncRecord<*>.baseVersion() = version.takeIf { it > 0 }
