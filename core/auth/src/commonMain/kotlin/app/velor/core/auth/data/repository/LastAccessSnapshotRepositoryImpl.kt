package app.velor.core.auth.data.repository

import app.velor.core.auth.data.session.SecureStringStore
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.model.lastaccess.LastAccessEntry
import app.velor.core.domain.model.lastaccess.LastAccessSnapshot
import app.velor.core.domain.repository.LastAccessSnapshotRepository
import co.touchlab.kermit.Logger
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.datetime.YearMonth
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.coroutines.cancellation.CancellationException

internal class LastAccessSnapshotRepositoryImpl(private val store: SecureStringStore) : LastAccessSnapshotRepository {

    private val lock = Mutex()

    override suspend fun getSnapshot(): LastAccessSnapshot? = lock.withLock {
        runSafely("read", null) {
            store.get()?.let { json.decodeFromString(StoredSnapshot.serializer(), it).toDomain() }
        }
    }

    override suspend fun save(snapshot: LastAccessSnapshot) = lock.withLock {
        runSafely("write", Unit) { store.put(json.encodeToString(StoredSnapshot.serializer(), snapshot.toStored())) }
    }

    override suspend fun clear() = lock.withLock { runSafely("clear", Unit) { store.remove() } }

    private suspend fun <T> runSafely(operation: String, fallback: T, block: suspend () -> T): T = try {
        block()
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        logger.e { "Last access $operation failed: ${error::class.simpleName}" }
        fallback
    }

    @Serializable
    private class StoredSnapshot(
        val userId: String,
        val year: Int,
        val month: Int,
        val today: Int? = null,
        val entries: List<StoredEntry>,
        val spendingShares: List<Int>,
    ) {
        fun toDomain() = LastAccessSnapshot(
            userId = userId,
            month = YearMonth(year, month),
            today = today,
            entries = entries.map { LastAccessEntry(it.day, it.sigla, it.name, it.toType()) },
            spendingShares = spendingShares,
        )
    }

    @Serializable
    private class StoredEntry(
        val day: Int,
        val sigla: String,
        val name: String,
        val income: Boolean = false,
        val type: String? = null,
    ) {
        fun toType(): TransactionType = type?.let { stored -> TransactionType.entries.firstOrNull { it.name == stored } }
            ?: if (income) TransactionType.INCOME else TransactionType.EXPENSE
    }

    private fun LastAccessSnapshot.toStored() = StoredSnapshot(
        userId = userId,
        year = month.year,
        month = month.month.ordinal + 1,
        today = today,
        entries = entries.map { StoredEntry(it.day, it.sigla, it.name, it.type == TransactionType.INCOME, it.type.name) },
        spendingShares = spendingShares,
    )

    private companion object {
        val json = Json { ignoreUnknownKeys = true }
        val logger = Logger.withTag("LastAccess")
    }
}
