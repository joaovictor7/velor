package app.velor.core.domain.finance.repository

import app.velor.core.domain.finance.model.Tag
import kotlinx.coroutines.flow.Flow
import kotlin.time.Instant

interface TagRepository {

    fun observeAll(): Flow<List<Tag>>

    suspend fun get(id: String): Tag?

    suspend fun upsert(tag: Tag)

    suspend fun delete(id: String, deletedAt: Instant)

    suspend fun restore(id: String, restoredAt: Instant)
}
