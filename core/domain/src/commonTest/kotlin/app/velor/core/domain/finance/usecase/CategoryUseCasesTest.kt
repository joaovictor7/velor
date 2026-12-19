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
        sigla: String = "pt",
        flow: CategoryFlow = CategoryFlow.EXPENSE,
    ) = CategoryDraft(id = id, name = name, sigla = sigla, flow = flow)

    private fun edit(category: Category, flow: CategoryFlow = category.flow, sigla: String = category.sigla) =
        draft(id = category.id, name = category.name, sigla = sigla, flow = flow)

    @Test
    fun `GIVEN a draft without id WHEN saving THEN a new category is created trimmed and in upper case`() = runTest {
        val result = save(draft())

        val saved = assertIs<FinanceResult.Success<Category>>(result).value
        assertEquals(saved, categories.get(saved.id))
        assertEquals("Pets", saved.name)
        assertEquals("PT", saved.sigla)
        assertEquals(null, saved.systemKey)
    }

    @Test
    fun `GIVEN a sigla used by a category of the other flow WHEN saving THEN it is blocked and nothing is written`() =
        runTest {
            val result = save(draft(sigla = "sl", flow = CategoryFlow.EXPENSE))

            assertEquals(FinanceError.DuplicateSigla, result.errorOrNull())
            assertEquals(defaults.size, categories.stored.size)
        }

    @Test
    fun `GIVEN a category WHEN saving it with its own sigla THEN it is not a duplicate`() = runTest {
        val result = save(edit(food, sigla = "al"))

        assertIs<FinanceResult.Success<Category>>(result)
    }

    @Test
    fun `GIVEN an edit of a category that is gone WHEN saving THEN not found comes back`() = runTest {
        val gone = CategoryDraft("gone", "Gone", "GO", CategoryFlow.EXPENSE, creating = false)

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
