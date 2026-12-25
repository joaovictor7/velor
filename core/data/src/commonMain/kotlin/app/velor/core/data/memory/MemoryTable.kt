package app.velor.core.data.memory

import app.velor.core.domain.finance.sync.SentRow
import app.velor.core.domain.finance.sync.SyncRecord
import kotlin.time.Instant

internal class MemoryRow<T>(
    val value: T,
    val deletedAt: Instant? = null,
    val version: Long = 0,
    val pendingSeq: Long = 0,
) {
    val isDeleted get() = deletedAt != null

    fun toSyncRecord() = SyncRecord(value, deletedAt, version, pendingSeq)
}

internal class MemoryRowType<T>(
    val id: (T) -> String,
    val createdAt: (T) -> Instant,
    val stored: (T) -> T,
    val touched: (T, Instant) -> T,
    liveOrder: Comparator<T>? = null,
) {
    val creationOrder: Comparator<T> = compareBy<T> { createdAt(it) }.thenBy { id(it) }
    val liveOrder: Comparator<T> = liveOrder ?: creationOrder
}

// Keeps identity equality: the storage tells that a table changed by comparing instances.
internal class MemoryTable<T>(
    private val type: MemoryRowType<T>,
    private val rows: Map<String, MemoryRow<T>> = emptyMap(),
) {
    private val creationRows: Comparator<MemoryRow<T>> = Comparator { a, b ->
        type.creationOrder.compare(a.value, b.value)
    }

    val all: List<MemoryRow<T>> by lazy { rows.values.sortedWith(creationRows) }

    val liveRows: List<MemoryRow<T>> by lazy {
        rows.values.filterNot { it.isDeleted }.sortedWith { a, b -> type.liveOrder.compare(a.value, b.value) }
    }

    val live: List<T> by lazy { liveRows.map { it.value } }

    val pendingCount: Int by lazy { rows.values.count { it.pendingSeq > 0 } }

    val pendingIds: Set<String> by lazy {
        rows.values.filter { it.pendingSeq > 0 }.mapTo(HashSet()) { type.id(it.value) }
    }

    val pendingStamp: Long by lazy { rows.values.sumOf { it.pendingSeq } }

    val values: Collection<MemoryRow<T>> get() = rows.values

    fun find(id: String): MemoryRow<T>? = rows[id]

    fun get(id: String): T? = rows[id]?.takeUnless { it.isDeleted }?.value

    fun pending(limit: Int, skip: Set<String>): List<MemoryRow<T>> = if (limit <= 0) {
        emptyList()
    } else {
        rows.values.filter { it.pendingSeq > 0 && type.id(it.value) !in skip }.sortedWith(creationRows).take(limit)
    }

    fun change(block: MemoryTableDraft<T>.() -> Unit): MemoryTable<T> {
        val draft = MemoryTableDraft(type, rows)
        draft.block()
        return draft.changed?.let { MemoryTable(type, it) } ?: this
    }
}

internal class MemoryTableDraft<T>(
    private val type: MemoryRowType<T>,
    private val source: Map<String, MemoryRow<T>>,
) {
    var changed: HashMap<String, MemoryRow<T>>? = null
        private set

    private fun find(id: String) = (changed ?: source)[id]

    private fun put(row: MemoryRow<T>) {
        val rows = changed ?: HashMap(source).also { changed = it }
        rows[type.id(row.value)] = row
    }

    fun upsert(value: T) {
        val current = find(type.id(value))
        put(
            MemoryRow(
                value = type.stored(value),
                deletedAt = current?.deletedAt,
                version = current?.version ?: 0,
                pendingSeq = (current?.pendingSeq ?: 0) + 1,
            ),
        )
    }

    fun insertMissing(value: T) {
        if (find(type.id(value)) == null) put(MemoryRow(type.stored(value), pendingSeq = 1))
    }

    fun softDelete(id: String, at: Instant) {
        val current = find(id)?.takeUnless { it.isDeleted } ?: return
        val time = at.toStoredPrecision()
        put(MemoryRow(type.touched(current.value, time), time, current.version, current.pendingSeq + 1))
    }

    fun restore(id: String, at: Instant) {
        val current = find(id)?.takeIf { it.isDeleted } ?: return
        val value = type.touched(current.value, at.toStoredPrecision())
        put(MemoryRow(value, null, current.version, current.pendingSeq + 1))
    }

    fun writeFromServer(value: T, deletedAt: Instant?, version: Long) {
        put(MemoryRow(type.stored(value), deletedAt?.toStoredPrecision(), version))
    }

    fun confirm(sent: SentRow): Boolean {
        val current = find(sent.id) ?: return false
        val cleared = current.pendingSeq == sent.pendingChange
        if (!cleared && sent.deletedAt != null) return false
        val deletedAt = current.deletedAt ?: sent.deletedAt?.takeIf { cleared }?.toStoredPrecision()
        put(
            MemoryRow(
                value = current.value,
                deletedAt = deletedAt,
                version = maxOf(current.version, sent.version),
                pendingSeq = if (cleared) 0 else current.pendingSeq,
            ),
        )
        return cleared
    }
}
