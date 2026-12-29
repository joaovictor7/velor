package app.velor.feature.insights.presentation.ui.tag.viewmodel

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.router.navkey.tags.TagEditNavKey
import app.velor.core.router.navkey.tags.TagReportNavKey
import app.velor.core.router.navkey.transactions.TransactionDetailNavKey
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeInstitutionRepository
import app.velor.core.testing.finance.FakeLedgerReadingRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.insights.TEST_NOW
import app.velor.feature.insights.TEST_TODAY
import app.velor.feature.insights.analytic.screen.TagReportScreenAnalytic
import app.velor.feature.insights.testAccount
import app.velor.feature.insights.testCategory
import app.velor.feature.insights.testExpense
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TagReportViewModelTest : BaseTest() {

    private class FlakyAccounts(private val delegate: FakeFinancialAccountRepository) :
        FinancialAccountRepository by delegate {
        var fail = true

        override fun observeAll(): Flow<List<FinancialAccount>> =
            if (fail) flow { error("disk") } else delegate.observeAll()
    }

    private val accounts = FakeFinancialAccountRepository(
        listOf(testAccount("a"), testAccount("usd", currency = "USD")),
    )
    private val transactions = FakeFinancialTransactionRepository()
    private val categories = FakeCategoryRepository(listOf(testCategory("food")))
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val dispatcher = UnconfinedTestDispatcher()
    private val trip = Tag("t1", "Viagem", TEST_NOW, TEST_NOW)
    private val tags = MutableStateFlow(listOf(trip))

    private fun viewModel(
        accountRepository: FinancialAccountRepository = accounts,
        tagFlow: Flow<List<Tag>> = tags,
    ) = TagReportViewModel(
        key = TagReportNavKey("t1"),
        analyticSender = analyticSender,
        observeLedger = ObserveLedgerUseCase(
            FakeLedgerReadingRepository(accountRepository, transactions),
            clock,
            dispatcher,
            principalCurrency = flowOf("BRL"),
        ),
        tags = tagFlow,
        categories = categories,
        series = FakeTransactionSeriesRepository(transactions = transactions),
        institutionRepository = FakeInstitutionRepository(),
        computation = dispatcher,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, TagReportScreenAnalytic),
    )

    private suspend fun store(id: String, cents: Long, accountId: String = "a", daysAhead: Int = 0) =
        transactions.upsert(
            testExpense(
                id,
                cents,
                accountId = accountId,
                date = TEST_TODAY.plus(daysAhead, DateTimeUnit.DAY),
                settled = daysAhead == 0,
            ).copy(tagIds = listOf("t1"), currency = if (accountId == "usd") "USD" else "BRL"),
        )

    @Test
    fun `GIVEN nothing read yet WHEN created THEN it is loading`() {
        val viewModel = viewModel(tagFlow = flow { awaitCancellation() })

        assertEquals(TagReportStatus.Loading, viewModel.uiState.value.status)
    }

    @Test
    fun `GIVEN a tag without entries WHEN opened THEN the report is empty`() {
        val state = viewModel().uiState.value

        assertEquals(TagReportStatus.Ready, state.status)
        assertEquals("Viagem", state.name)
        assertEquals(0, state.count)
        assertTrue(state.currencies.isEmpty())
    }

    @Test
    fun `GIVEN two currencies and a future entry WHEN opened THEN each has its block and the future is apart`() =
        runTest {
            store("now", 3_000L)
            store("later", 500L, daysAhead = 5)
            store("abroad", 700L, accountId = "usd")

            val state = viewModel().uiState.value

            assertEquals(listOf("BRL", "USD"), state.currencies.map { it.currencyCode })
            val principal = state.currencies.first()
            assertEquals(3_000L, principal.spentCents)
            assertEquals(500L, principal.toPayCents)
            assertEquals(TransactionType.EXPENSE, principal.splitType)
            assertEquals(listOf("Categoria food" to 100), principal.categories.map { it.name to it.percent })
            assertEquals(700L, state.currencies.last().spentCents)
            assertEquals(setOf("now", "abroad"), state.entries.map { it.id }.toSet())
            assertEquals(listOf("later"), state.upcoming.map { it.id })
            assertEquals(3, state.count)
        }

    @Test
    fun `GIVEN an open report WHEN the tag is deleted THEN it says not found and comes back on undo`() {
        val viewModel = viewModel()

        tags.value = emptyList()

        assertEquals(TagReportStatus.NotFound, viewModel.uiState.value.status)
        tags.value = listOf(trip)
        assertEquals(TagReportStatus.Ready, viewModel.uiState.value.status)
    }

    @Test
    fun `GIVEN a failed reading WHEN retried THEN the report shows`() {
        val flaky = FlakyAccounts(accounts)
        val viewModel = viewModel(accountRepository = flaky)
        assertEquals(TagReportStatus.Error, viewModel.uiState.value.status)

        flaky.fail = false
        viewModel.retry()

        assertEquals(TagReportStatus.Ready, viewModel.uiState.value.status)
    }

    @Test
    fun `GIVEN the report WHEN editing and opening an entry THEN it goes to the form and the detail`() = runTest {
        val viewModel = viewModel()
        val events = mutableListOf<TagReportUiEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiEvent.toList(events) }

        viewModel.edit()
        viewModel.openEntry("now")

        assertEquals(
            listOf(TagEditNavKey("t1"), TransactionDetailNavKey("now")),
            events.map { (it as TagReportUiEvent.NavigateTo).navigationModel.navKey },
        )
    }
}
