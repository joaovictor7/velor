package app.velor.core.data.repository

import app.velor.core.data.database.UserDatabaseProvider
import app.velor.core.data.database.observe
import app.velor.core.data.database.use
import app.velor.core.data.mapper.toDomain
import app.velor.core.data.mapper.readableOrNull
import app.velor.core.data.mapper.readableOrSkipped
import app.velor.core.data.mapper.toEntity
import app.velor.core.database.VelorDatabase
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.repository.CategoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlin.time.Instant

internal class CategoryRepositoryImpl(
    private val databases: UserDatabaseProvider<VelorDatabase>,
) : CategoryRepository {

    override fun observeAll(): Flow<List<Category>> =
        databases.observe { db ->
            db.categoryDao().observeAll().map { list -> list.readableOrSkipped { it.toDomain() } }
        }

    override suspend fun get(id: String): Category? =
        databases.use { db -> db.categoryDao().get(id).readableOrNull { it.toDomain() } }

    override suspend fun upsert(category: Category) = databases.use { it.categoryDao().upsert(category.toEntity()) }

    override suspend fun insertMissing(categories: List<Category>) {
        databases.use { db -> db.categoryDao().insertMissing(categories.map { it.toEntity() }) }
    }

    override suspend fun delete(id: String, deletedAt: Instant) =
        databases.use { it.categoryDao().softDelete(id, deletedAt.toEpochMilliseconds()) }

    override suspend fun restore(id: String, restoredAt: Instant) =
        databases.use { it.categoryDao().restore(id, restoredAt.toEpochMilliseconds()) }
}
