package app.velor.core.data.memory

import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.repository.TagRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Instant

internal class MemoryTagRepository(
    private val storage: MemoryFinanceStorage,
) : TagRepository {

    override fun observeAll(): Flow<List<Tag>> = storage.observe { it.tags }.map { it.live }

    override suspend fun get(id: String): Tag? = storage.read { it.tags.get(id) }

    override suspend fun upsert(tag: Tag) = write { upsert(tag) }

    override suspend fun delete(id: String, deletedAt: Instant) = write { softDelete(id, deletedAt) }

    override suspend fun restore(id: String, restoredAt: Instant) = write { restore(id, restoredAt) }

    private suspend fun write(change: MemoryTableDraft<Tag>.() -> Unit) =
        storage.write { it.copy(tags = it.tags.change(change)) }
}
