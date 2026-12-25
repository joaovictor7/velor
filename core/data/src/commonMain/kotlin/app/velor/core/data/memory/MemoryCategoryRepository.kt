package app.velor.core.data.memory

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.repository.CategoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Instant

internal class MemoryCategoryRepository(
    private val storage: MemoryFinanceStorage,
) : CategoryRepository {

    override fun observeAll(): Flow<List<Category>> = storage.observe { it.categories }.map { it.live }

    override suspend fun get(id: String): Category? = storage.read { it.categories.get(id) }

    override suspend fun upsert(category: Category) = write { upsert(category) }

    override suspend fun insertMissing(categories: List<Category>) = write { categories.forEach { insertMissing(it) } }

    override suspend fun delete(id: String, deletedAt: Instant) = write { softDelete(id, deletedAt) }

    override suspend fun restore(id: String, restoredAt: Instant) = write { restore(id, restoredAt) }

    private suspend fun write(change: MemoryTableDraft<Category>.() -> Unit) =
        storage.write { it.copy(categories = it.categories.change(change)) }
}
