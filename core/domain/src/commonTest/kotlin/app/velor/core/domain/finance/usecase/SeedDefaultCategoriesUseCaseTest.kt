package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.FakeIdGenerator
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.provider.FinanceClock
import app.velor.core.domain.finance.repository.CategoryRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class SeedDefaultCategoriesUseCaseTest {

    private class FakeCategories : CategoryRepository {
        val rows = linkedMapOf<String, Category>()
        val deleted = mutableSetOf<String>()

        override fun observeAll(): Flow<List<Category>> = flowOf(rows.values.filter { it.id !in deleted })

        override suspend fun get(id: String) = rows[id]?.takeIf { id !in deleted }

        override suspend fun upsert(category: Category) {
            rows[category.id] = category
        }

        override suspend fun insertMissing(categories: List<Category>) {
            categories.forEach { val _ = rows.getOrPut(it.id) { it } }
        }

        override suspend fun delete(id: String, deletedAt: Instant) {
            deleted += id
        }

        override suspend fun restore(id: String, restoredAt: Instant) {
            deleted -= id
        }
    }

    private val repository = FakeCategories()
    private val clock = object : FinanceClock {
        override fun today(): LocalDate = TODAY

        override fun now(): Instant = NOW

        override fun observeToday(): Flow<LocalDate> = flowOf(TODAY)
    }
    private val seed = SeedDefaultCategoriesUseCase(repository, FakeIdGenerator(), clock)

    @Test
    fun `GIVEN an empty database WHEN seeding twice THEN the defaults exist once`() = runTest {
        seed { it.key }
        seed { it.key }

        assertEquals(DefaultCategory.entries.size, repository.rows.size)
    }

    @Test
    fun `GIVEN a renamed and a deleted default WHEN seeding again THEN neither is changed or brought back`() = runTest {
        seed { it.key }
        val payments = repository.rows.getValue("category-payments")
        repository.upsert(payments.copy(name = "My name"))
        repository.delete("category-housing", NOW)

        seed { "other" }

        assertEquals("My name", repository.get("category-payments")?.name)
        assertEquals(null, repository.get("category-housing"))
    }
}
