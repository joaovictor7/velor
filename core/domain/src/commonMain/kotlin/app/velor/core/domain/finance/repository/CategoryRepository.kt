package app.velor.core.domain.finance.repository

import app.velor.core.domain.finance.model.Category
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

interface CategoryRepository {

    /** Categories not deleted. */
    fun observeAll(): Flow<List<Category>>

    suspend fun get(id: String): Category?

    /** Writes the row but keeps it deleted if it was: only [restore] brings a deleted one back. */
    suspend fun upsert(category: Category)

    /** Inserts only the categories whose id does not exist yet, deleted ones included. Atomic. */
    suspend fun insertMissing(categories: List<Category>)

    /** Marks only the category as deleted; transactions that use it are not rewritten. */
    suspend fun delete(id: String, deletedAt: Instant)

    /** Brings a deleted category back as it was stored; does nothing if it is not deleted. */
    suspend fun restore(id: String, restoredAt: Instant)
}
