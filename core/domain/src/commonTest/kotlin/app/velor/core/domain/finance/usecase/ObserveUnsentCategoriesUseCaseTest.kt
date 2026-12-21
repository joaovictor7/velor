package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.testing.finance.FakeSyncLocalStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant

class ObserveUnsentCategoriesUseCaseTest {

    private val store = FakeSyncLocalStore()
    private val refused = MutableStateFlow(emptySet<String>())
    private val useCase = ObserveUnsentCategoriesUseCase(store, refused)

    private fun category(id: String) = Category(
        id = id,
        name = "Category $id",
        sigla = "CA",
        flow = CategoryFlow.EXPENSE,
        systemKey = null,
        createdAt = Instant.fromEpochMilliseconds(1),
        updatedAt = Instant.fromEpochMilliseconds(1),
    )

    @Test
    fun `GIVEN categories with a pending change WHEN observing THEN only those are unsent`() = runTest {
        store.categories.save(category("pending"))
        store.categories.seed(category("sent"), version = 1)

        assertEquals(setOf("pending"), useCase().first())
    }

    @Test
    fun `GIVEN an unsent category WHEN the server refuses it THEN it is no longer flagged`() = runTest {
        store.categories.save(category("kept"))
        store.categories.save(category("refused"))
        refused.value = setOf("refused")

        assertEquals(setOf("kept"), useCase().first())
    }
}
