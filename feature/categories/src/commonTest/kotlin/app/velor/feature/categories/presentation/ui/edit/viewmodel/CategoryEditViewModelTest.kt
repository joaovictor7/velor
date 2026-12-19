package app.velor.feature.categories.presentation.ui.edit.viewmodel

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.domain.finance.usecase.DeleteCategoryUseCase
import app.velor.core.domain.finance.usecase.GetCategoryUsageUseCase
import app.velor.core.domain.finance.usecase.SaveCategoryUseCase
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import app.velor.core.testing.finance.SequentialIdGenerator
import app.velor.core.testing.messaging.RecordingMessenger
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.categories.analytic.screen.CategoryEditScreenAnalytic
import app.velor.feature.categories.presentation.TEST_NOW
import app.velor.feature.categories.presentation.TEST_TODAY
import app.velor.feature.categories.presentation.message.CategoryMessage
import app.velor.feature.categories.presentation.testCategory
import app.velor.feature.categories.presentation.testTransaction
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CategoryEditViewModelTest : BaseTest() {

    private val categories = FakeCategoryRepository()
    private val transactions = FakeFinancialTransactionRepository()
    private val series = FakeTransactionSeriesRepository(
        listOf(
            TransactionSeries(
                id = "s1",
                kind = SeriesKind.MONTHLY,
                accountId = "acc",
                categoryId = "repeated",
                amountCents = -1_000L,
                startDate = TEST_TODAY,
                createdAt = TEST_NOW,
                updatedAt = TEST_NOW,
            ),
        ),
    )
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val ids = SequentialIdGenerator()
    private val messenger = RecordingMessenger<CategoryMessage>()
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val usage = GetCategoryUsageUseCase(transactions, series)

    private fun create(
        categoryId: String? = null,
        income: Boolean = false,
        observed: CategoryRepository = categories,
    ) = CategoryEditViewModel(
        categoryId = categoryId,
        initialIncome = income,
        analyticSender = analyticSender,
        categories = observed,
        saveCategory = SaveCategoryUseCase(categories, usage, clock, ids),
        deleteCategory = DeleteCategoryUseCase(categories, clock),
        categoryUsage = usage,
        messenger = messenger,
        clock = clock,
        ids = ids,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, CategoryEditScreenAnalytic),
    ).also { lastViewModel = it }

    private var lastViewModel: CategoryEditViewModel? = null
    private val state get() = lastViewModel!!.uiState.value

    @Test
    fun `GIVEN a new category on the income tab WHEN created THEN the form starts as income and clean`() = runTest {
        create(income = true)

        assertTrue(state.loaded)
        assertEquals(CategoryFlow.INCOME, state.form.flow)
        assertFalse(state.dirty)
    }

    @Test
    fun `GIVEN an untouched sigla WHEN typing the name THEN the sigla follows until it is edited`() = runTest {
        val viewModel = create()

        viewModel.setName("Cartao de mercado")
        assertEquals("CM", state.form.sigla)

        viewModel.setSigla("zz")
        viewModel.setName("Pets")
        assertEquals("ZZ", state.form.sigla)
    }

    @Test
    fun `GIVEN a typed sigla WHEN clearing it THEN the suggestion for the name returns and follows the name`() = runTest {
        val viewModel = create()
        viewModel.setName("Pets")
        viewModel.setSigla("zz")

        viewModel.setSigla("")
        viewModel.setName("Pets e mais")

        assertEquals("PM", state.form.sigla)
    }

    @Test
    fun `GIVEN the suggestion is used by another category WHEN typing the name THEN it picks a free sigla`() = runTest {
        categories.upsert(testCategory("a", name = "Alimentacao", sigla = "PE"))
        val viewModel = create()

        viewModel.setName("Pets")

        assertEquals("PT", state.form.sigla)
    }

    @Test
    fun `GIVEN a sigla used by another category WHEN typing it THEN names the owner and blocks saving`() = runTest {
        categories.upsert(testCategory("a", name = "Alimentacao", sigla = "AL"))
        val viewModel = create()
        viewModel.setName("Outra")

        viewModel.setSigla("al")
        viewModel.save()

        assertEquals("Alimentacao", state.siglaOwner)
        assertEquals(1, categories.stored.size)
        assertFalse(state.formStatus.saved)
    }

    @Test
    fun `GIVEN a valid form WHEN saving THEN stores the category once and closes`() = runTest {
        val viewModel = create()
        viewModel.setName("Pets")

        viewModel.save()
        viewModel.save()

        assertTrue(state.formStatus.saved)
        assertTrue(state.formStatus.closed)
        assertEquals(listOf("Pets"), categories.stored.map { it.name })
    }

    @Test
    fun `GIVEN an empty name WHEN saving THEN the name error shows and clears when typing`() = runTest {
        val viewModel = create()
        viewModel.setSigla("pt")

        viewModel.save()
        assertTrue(state.nameError)
        assertFalse(state.formStatus.saving)

        viewModel.setName("Pets")
        assertFalse(state.nameError)
    }

    @Test
    fun `GIVEN a category with entries WHEN editing THEN the flow is locked and cannot be changed`() = runTest {
        categories.upsert(testCategory("a", sigla = "AL"))
        transactions.upsert(testTransaction("t", "a"))
        val viewModel = create("a")

        viewModel.setFlow(CategoryFlow.INCOME)

        assertTrue(state.flowLocked)
        assertEquals(CategoryFlow.EXPENSE, state.form.flow)
    }

    @Test
    fun `GIVEN a protected category WHEN editing THEN it is locked and cannot be deleted`() = runTest {
        categories.upsert(testCategory("o", name = "Outros", sigla = "OU", systemKey = "other_expense"))
        val viewModel = create("o")

        viewModel.requestDelete()

        assertTrue(state.flowLocked)
        assertTrue(state.isProtected)
        assertNull(state.deleteUsage)
    }

    @Test
    fun `GIVEN a category with 2 entries WHEN asking to delete THEN the confirmation counts them`() = runTest {
        categories.upsert(testCategory("a", sigla = "AL"))
        transactions.upsert(testTransaction("t1", "a"))
        transactions.upsert(testTransaction("t2", "a"))
        val viewModel = create("a")

        viewModel.requestDelete()

        assertEquals(2, state.deleteUsage?.transactions)
        viewModel.dismissDelete()
        assertNull(state.deleteUsage)
        assertEquals(1, categories.stored.size)
    }

    @Test
    fun `GIVEN the confirmation WHEN deleting THEN closes and the undo restores the category`() = runTest {
        categories.upsert(testCategory("a", sigla = "AL"))
        val viewModel = create("a")
        viewModel.requestDelete()

        viewModel.confirmDelete()

        assertTrue(state.formStatus.closed)
        assertTrue(categories.stored.isEmpty())
        assertEquals(listOf(CategoryMessage.Deleted), messenger.shown.map { it.message })
        messenger.shown.single().undo?.invoke()
        assertEquals(1, categories.stored.size)
    }

    @Test
    fun `GIVEN a failing write WHEN deleting THEN an error toast shows and the screen stays`() = runTest {
        categories.upsert(testCategory("a", sigla = "AL"))
        val viewModel = create("a")
        viewModel.requestDelete()
        categories.failure = IllegalStateException("db")

        viewModel.confirmDelete()

        assertFalse(state.formStatus.closed)
        assertEquals(listOf(CategoryMessage.Failed), messenger.shown.map { it.message })
        assertFalse(state.busy)
    }

    @Test
    fun `GIVEN a changed form WHEN asking to close THEN confirms the discard only when changed`() = runTest {
        val clean = create()
        clean.requestClose()
        assertTrue(state.formStatus.closed)

        val changed = create()
        changed.setName("Pets")
        changed.requestClose()
        assertTrue(state.formStatus.discardConfirmVisible)
        changed.discard()
        assertTrue(state.formStatus.closed)
    }

    @Test
    fun `GIVEN a category that is gone WHEN opening it THEN shows not found`() = runTest {
        create("gone")

        assertTrue(state.notFound)
    }

    @Test
    fun `GIVEN a created category WHEN the list updates THEN it does not conflict with itself`() = runTest {
        val viewModel = create()
        viewModel.setName("Pets")

        viewModel.save()

        assertTrue(state.formStatus.saved)
        assertNull(state.siglaOwner)
    }

    @Test
    fun `GIVEN the list has not arrived WHEN saving a repeated sigla THEN the repeated sigla message shows`() = runTest {
        categories.upsert(testCategory("a", name = "Alimentacao", sigla = "AL"))
        val unobserved = object : CategoryRepository by categories {
            override fun observeAll() = emptyFlow<List<Category>>()
        }
        val viewModel = create(observed = unobserved)
        viewModel.setName("Outra")
        viewModel.setSigla("AL")

        viewModel.save()

        assertNull(state.siglaOwner)
        assertTrue(state.siglaDuplicate)
        assertFalse(state.saveFailed)
        viewModel.setSigla("OU")
        assertFalse(state.siglaDuplicate)
    }

    @Test
    fun `GIVEN a repeated sigla message WHEN the name changes THEN the message is cleared`() = runTest {
        categories.upsert(testCategory("a", name = "Alimentacao", sigla = "AL"))
        val unobserved = object : CategoryRepository by categories {
            override fun observeAll() = emptyFlow<List<Category>>()
        }
        val viewModel = create(observed = unobserved)
        viewModel.setName("Outra")
        viewModel.setSigla("AL")
        viewModel.save()
        assertTrue(state.siglaDuplicate)

        viewModel.setName("Outra coisa")

        assertFalse(state.siglaDuplicate)
    }

    @Test
    fun `GIVEN a category deleted elsewhere WHEN saving THEN not found and closing asks nothing`() = runTest {
        categories.upsert(testCategory("a", name = "Alimentacao", sigla = "AL"))
        val viewModel = create("a")
        viewModel.setName("Outro nome")
        categories.delete("a", TEST_NOW)

        viewModel.save()
        viewModel.requestClose()

        assertTrue(state.notFound)
        assertFalse(state.dirty)
        assertTrue(state.formStatus.closed)
        assertFalse(state.formStatus.discardConfirmVisible)
    }

    @Test
    fun `GIVEN a category with repetitions WHEN asking to delete THEN the usage counts them too`() = runTest {
        categories.upsert(testCategory("repeated", sigla = "RE"))
        val viewModel = create("repeated")

        viewModel.requestDelete()

        assertEquals(0, state.deleteUsage?.transactions)
        assertEquals(1, state.deleteUsage?.series)
    }
}
