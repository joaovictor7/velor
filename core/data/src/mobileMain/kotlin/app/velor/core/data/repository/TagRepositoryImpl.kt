package app.velor.core.data.repository

import app.velor.core.data.database.UserDatabaseProvider
import app.velor.core.data.database.observe
import app.velor.core.data.database.use
import app.velor.core.data.mapper.toDomain
import app.velor.core.data.mapper.toEntity
import app.velor.core.database.VelorDatabase
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.repository.TagRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Instant

internal class TagRepositoryImpl(
    private val databases: UserDatabaseProvider<VelorDatabase>,
) : TagRepository {

    override fun observeAll(): Flow<List<Tag>> =
        databases.observe { db ->
            db.tagDao().observeAll().map { list -> list.map { it.toDomain() } }
        }

    override suspend fun get(id: String): Tag? = databases.use { db -> db.tagDao().get(id)?.toDomain() }

    override suspend fun upsert(tag: Tag) = databases.use { it.tagDao().upsert(tag.toEntity()) }

    override suspend fun delete(id: String, deletedAt: Instant) =
        databases.use { it.tagDao().softDelete(id, deletedAt.toEpochMilliseconds()) }

    override suspend fun restore(id: String, restoredAt: Instant) =
        databases.use { it.tagDao().restore(id, restoredAt.toEpochMilliseconds()) }
}
