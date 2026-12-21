package app.velor.feature.categories.presentation.ui.categories.viewmodel

import app.cash.turbine.test
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.repository.CategoryRepository
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.categories.CategoryEditNavKey
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.categories.analytic.screen.CategoriesScreenAnalytic
import app.velor.feature.categories.presentation.testCategory
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CategoriesViewModelTest : BaseTest() {

    private class FlakyCategories(private val delegate: CategoryRepository) : CategoryRepository by delegate {
        var failing = true

        override fun observeAll(): Flow<List<Category>> = flow {
            if (failing) error("categories failed")
            emitAll(delegate.observeAll())
        }
    }

    private val categories = FakeCategoryRepository()
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)

    private fun viewModel(
        repository: CategoryRepository = categories,
        unsentIds: Flow<Set<String>> = flowOf(emptySet()),
    ) = CategoriesViewModel(
        analyticSender = analyticSender,
        categories = repository,
        unsentIds = unsentIds,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, CategoriesScreenAnalytic),
    )

    @Test
    fun `GIVEN categories of both flows WHEN created THEN lists the expenses with the protected one last`() = runTest {
        categories.upsert(testCategory("o", name = "Outros", sigla = "OU", systemKey = "other_expense"))
        categories.upsert(testCategory("b", name = "Banco", sigla = "BA"))
        categories.upsert(testCategory("a", name = "alimentacao", sigla = "AL"))
        categories.upsert(testCategory("s", name = "Salario", sigla = "SL", flow = CategoryFlow.INCOME))

        val state = viewModel().uiState.value

        assertEquals(CategoriesStatus.Ready, state.status)
        assertEquals(listOf("a", "b", "o"), state.visible.map { it.id })
    }

    @Test
    fun `GIVEN categories not sent yet WHEN the set changes THEN only those are flagged`() = runTest {
        categories.upsert(testCategory("a", name = "Alimentacao", sigla = "AL"))
        categories.upsert(testCategory("b", name = "Banco", sigla = "BA"))
        val unsent = MutableStateFlow(setOf("b"))
        val viewModel = viewModel(unsentIds = unsent)

        assertEquals(listOf("b"), viewModel.uiState.value.visible.filter { it.unsent }.map { it.id })

        unsent.value = emptySet()

        assertTrue(viewModel.uiState.value.visible.none { it.unsent })
    }

    @Test
    fun `GIVEN the income tab WHEN selecting it THEN lists only the income and empty when there is none`() = runTest {
        categories.upsert(testCategory("b", flow = CategoryFlow.EXPENSE))
        val viewModel = viewModel()

        viewModel.selectFlow(CategoryFlow.INCOME)

        assertTrue(viewModel.uiState.value.visible.isEmpty())
        assertEquals(CategoriesStatus.Ready, viewModel.uiState.value.status)
    }

    @Test
    fun `GIVEN a failing source WHEN retrying after it recovers THEN the list shows`() = runTest {
        categories.upsert(testCategory("a"))
        val flaky = FlakyCategories(categories)
        val viewModel = viewModel(flaky)
        assertEquals(CategoriesStatus.Error, viewModel.uiState.value.status)

        flaky.failing = false
        viewModel.retry()

        assertEquals(CategoriesStatus.Ready, viewModel.uiState.value.status)
        assertEquals(1, viewModel.uiState.value.visible.size)
    }

    @Test
    fun `GIVEN the income tab WHEN creating THEN opens the form for income and opening one passes its id`() = runTest {
        val viewModel = viewModel()
        viewModel.selectFlow(CategoryFlow.INCOME)

        viewModel.uiEvent.test {
            viewModel.newCategory()
            viewModel.openCategory("a")
            assertEquals(
                CategoriesUiEvent.NavigateTo(NavigationModel(CategoryEditNavKey(incomeFlow = true))),
                awaitItem(),
            )
            assertEquals(CategoriesUiEvent.NavigateTo(NavigationModel(CategoryEditNavKey("a"))), awaitItem())
        }
    }
}
