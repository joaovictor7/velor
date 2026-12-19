package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.FakeIdGenerator
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryDraft
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.rule.SeriesWrite
import app.velor.core.domain.finance.rule.defaultCategories
import app.velor.core.domain.finance.series
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class CategoryUseCasesTest {

    private val ids = FakeIdGenerator()
    private val defaults = defaultCategories(ids, NOW) { it.key }
    private val categories = FakeCategoryRepository(defaults)
    private val transactions = FakeFinancialTransactionRepository()
    private val series = FakeTransactionSeriesRepository()
    private val clock = FakeFinanceClock(today = TODAY, now = NOW)

    private val usage = GetCategoryUsageUseCase(transactions, series)
    private val save = SaveCategoryUseCase(categories, usage, clock, ids)
    private val delete = DeleteCategoryUseCase(categories, clock)

    private val food = defaults.first { it.systemKey == "food" }
    private val other = defaults.first { it.systemKey == "other_expense" }

    private fun draft(
        id: String? = null,
        name: String = " Pets ",
        flow: CategoryFlow = CategoryFlow.EXPENSE,
        icon: String? = null,
    ) = CategoryDraft(id = id, name = name, flow = flow, icon = icon)

    private fun edit(category: Category, flow: CategoryFlow = category.flow, icon: String? = null) =
        draft(id = category.id, name = category.name, flow = flow, icon = icon)

    @Test
    fun `GIVEN a draft without id WHEN saving THEN a new category is created trimmed with a sigla`() = runTest {
        val result = save(draft())

        val saved = assertIs<FinanceResult.Success<Category>>(result).value
        assertEquals(saved, categories.get(saved.id))
        assertEquals("Pets", saved.name)
        assertEquals("PE", saved.sigla)
        assertEquals(null, saved.systemKey)
    }

    @Test
    fun `GIVEN a sigla already used WHEN saving THEN it is saved with a free sigla`() = runTest {
        val result = save(draft(name = "Sustento"))

        val saved = assertIs<FinanceResult.Success<Category>>(result).value
        assertEquals(2, saved.sigla.length)
        assertEquals(1, categories.stored.count { it.sigla == saved.sigla })
    }

    @Test
    fun `GIVEN a name whose letters grow when uppercased WHEN saving THEN the sigla stays with 2 letters`() = runTest {
        val saved = assertIs<FinanceResult.Success<Category>>(save(draft(name = "ßa"))).value

        assertEquals(2, saved.sigla.length)
    }

    @Test
    fun `GIVEN a name without letters WHEN saving THEN the sigla is padded and never blocks`() = runTest {
        val saved = assertIs<FinanceResult.Success<Category>>(save(draft(name = "!"))).value

        assertEquals("--", saved.sigla)
    }

    @Test
    fun `GIVEN a chosen icon WHEN saving THEN the key is stored`() = runTest {
        val saved = assertIs<FinanceResult.Success<Category>>(save(draft(icon = " pet "))).value

        assertEquals("pet", saved.icon)
        assertEquals("pet", categories.get(saved.id)?.icon)
    }

    @Test
    fun `GIVEN a key from a newer version WHEN saving and editing THEN the key is kept`() = runTest {
        val saved = assertIs<FinanceResult.Success<Category>>(save(draft(icon = "from_the_future"))).value
        assertEquals("from_the_future", saved.icon)

        save(edit(saved, flow = saved.flow))
        assertEquals("from_the_future", categories.get(saved.id)?.icon)
    }

    @Test
    fun `GIVEN an icon with unsafe characters WHEN saving THEN it is invalid and nothing is written`() = runTest {
        val before = categories.stored.size

        assertEquals(FinanceError.InvalidIcon, save(draft(icon = "../etc")).errorOrNull())
        assertEquals(before, categories.stored.size)
    }

    @Test
    fun `GIVEN a stored icon WHEN editing without choosing one THEN the icon stays`() = runTest {
        val saved = assertIs<FinanceResult.Success<Category>>(save(draft(icon = "pet"))).value

        save(edit(saved))

        assertEquals("pet", categories.get(saved.id)?.icon)
    }

    @Test
    fun `GIVEN an edit of a category that is gone WHEN saving THEN not found comes back`() = runTest {
        val gone = CategoryDraft("gone", "Gone", CategoryFlow.EXPENSE, creating = false)

        assertEquals(FinanceError.CategoryNotFound, save(gone).errorOrNull())
    }

    @Test
    fun `GIVEN a category in use by entries or a series WHEN changing its flow THEN the flow is locked`() = runTest {
        transactions.upsert(transaction("t", categoryId = food.id))
        assertEquals(FinanceError.FlowLocked, save(edit(food, flow = CategoryFlow.INCOME)).errorOrNull())

        val groceries = defaults.first { it.systemKey == "groceries" }
        series.apply(SeriesWrite(series = series("s").copy(categoryId = groceries.id), at = NOW))
        assertEquals(FinanceError.FlowLocked, save(edit(groceries, flow = CategoryFlow.INCOME)).errorOrNull())
    }

    @Test
    fun `GIVEN a category without entries WHEN changing its flow THEN it is saved`() = runTest {
        val result = save(edit(food, flow = CategoryFlow.INCOME))

        assertEquals(CategoryFlow.INCOME, categories.get(food.id)?.flow)
        assertIs<FinanceResult.Success<Category>>(result)
    }

    @Test
    fun `GIVEN a protected category WHEN changing its flow THEN it is locked even without entries`() = runTest {
        assertEquals(FinanceError.FlowLocked, save(edit(other, flow = CategoryFlow.INCOME)).errorOrNull())
    }

    @Test
    fun `GIVEN a category WHEN deleting THEN it is deleted and its entries keep their category id`() = runTest {
        transactions.upsert(transaction("t", categoryId = food.id))

        assertTrue(delete(food.id))

        assertEquals(null, categories.get(food.id))
        assertEquals(1, usage(food.id).transactions)
    }

    @Test
    fun `GIVEN a protected or missing category WHEN deleting THEN nothing is deleted`() = runTest {
        assertFalse(delete(other.id))
        assertFalse(delete("gone"))

        assertEquals(defaults.size, categories.stored.size)
    }
}
