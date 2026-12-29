package app.velor.feature.transactions.presentation.ui.ledger.viewmodel

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.designsystem.component.ledger.LedgerEntryStatus
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.Institution
import app.velor.core.domain.finance.model.InstitutionCatalog
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.rule.GenericEntryTitles
import app.velor.core.domain.finance.rule.StatementFilter
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.OverduePayment
import app.velor.core.domain.finance.usecase.SetTransactionSettledUseCase
import app.velor.core.domain.finance.usecase.SettleEntryUseCase
import app.velor.core.domain.finance.usecase.UndoSaveTransactionUseCase
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeInstitutionRepository
import app.velor.core.testing.finance.FakeLedgerReadingRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import app.velor.core.testing.messaging.RecordingMessenger
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.transactions.analytic.screen.LedgerScreenAnalytic
import app.velor.feature.transactions.presentation.TEST_NOW
import app.velor.feature.transactions.presentation.TEST_TODAY
import app.velor.feature.transactions.presentation.message.TransactionMessage
import app.velor.feature.transactions.presentation.testAccount
import app.velor.feature.transactions.presentation.testCategory
import app.velor.feature.transactions.presentation.testTransaction
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

class LedgerViewModelTest : BaseTest() {

    private val accounts = FakeFinancialAccountRepository(listOf(testAccount("a")))
    private val categories = FakeCategoryRepository(
        listOf(testCategory("food"), testCategory("pay", CategoryFlow.INCOME)),
    )
    private val transactions = FakeFinancialTransactionRepository(
        listOf(
            testTransaction("paid"),
            testTransaction("pending", settled = false),
        ),
    )
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val messenger = RecordingMessenger<TransactionMessage>()
    private val dispatcher = UnconfinedTestDispatcher()
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)

    private fun viewModel(
        institutions: InstitutionRepository = FakeInstitutionRepository(),
        accountRepository: FinancialAccountRepository = accounts,
        transactionRepository: FinancialTransactionRepository = transactions,
        resumeSync: Flow<Boolean> = flowOf(false),
    ) = LedgerViewModel(
        key = null,
        analyticSender = analyticSender,
        observeLedger = ObserveLedgerUseCase(
            FakeLedgerReadingRepository(accountRepository, transactionRepository),
            clock,
            dispatcher,
            resumeSync = resumeSync,
        ),
        categories = categories,
        series = FakeTransactionSeriesRepository(),
        institutions = institutions,
        settleEntry = SettleEntryUseCase(
            SetTransactionSettledUseCase(transactions, accounts, FakeTransactionSeriesRepository(), clock),
            UndoSaveTransactionUseCase(transactions, clock),
            clock,
        ),
        messenger = messenger,
        clock = clock,
        entryTitles = { GenericEntryTitles(transfer = "Transferencia", adjustment = "Ajuste") },
        computation = dispatcher,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, LedgerScreenAnalytic),
    )

    private fun LedgerViewModel.entryIds() = content.items
        .filterIsInstance<LedgerListItem.Entry>().map { it.entry.id }

    @Test
    fun `GIVEN entries of the month WHEN opening THEN the current month shows with the today day and a scroll to today`() =
        runTest {
            val viewModel = viewModel()

            val state = viewModel.uiState.value
            assertEquals(LedgerStatus.Ready, state.status)
            assertEquals(YearMonth(2026, 6), state.month)
            assertEquals(ScrollTarget.Today, state.loaded.scroll.target)
            assertEquals(setOf("paid", "pending"), viewModel.entryIds().toSet())
            assertTrue(state.loaded.items.any { it is LedgerListItem.DayHeader && it.today })
        }

    private suspend fun givenMarkedInstallment(settled: Boolean) {
        transactions.upsert(
            testTransaction("marked", date = LocalDate(2026, 6, 10), settled = settled)
                .copy(onNextStatement = true, seriesId = "s", installmentNumber = 1),
        )
    }

    private fun LedgerViewModel.dayOf(date: LocalDate) = content.items
        .filterIsInstance<LedgerListItem.DayHeader>().first { it.date == date }

    @Test
    fun `GIVEN a pending marked installment WHEN opening its month THEN it is on the next invoice and its day has no total`() =
        runTest {
            givenMarkedInstallment(settled = false)
            val viewModel = viewModel()

            val entry = viewModel.content.items.filterIsInstance<LedgerListItem.Entry>()
                .first { it.entry.id == "marked" }.entry
            assertEquals(LedgerEntryStatus.NextInvoice, entry.status)
            assertEquals(7, entry.statementMonth)
            assertTrue(entry.canPay)
            assertNull(viewModel.dayOf(LocalDate(2026, 6, 10)).totalCents)
        }

    @Test
    fun `GIVEN a paid marked installment WHEN opening its month THEN it is paid on the next invoice and its day has no total`() =
        runTest {
            givenMarkedInstallment(settled = true)
            val viewModel = viewModel()

            val entry = viewModel.content.items.filterIsInstance<LedgerListItem.Entry>()
                .first { it.entry.id == "marked" }.entry
            assertEquals(LedgerEntryStatus.NextInvoicePaid, entry.status)
            assertNull(viewModel.dayOf(LocalDate(2026, 6, 10)).totalCents)
        }

    @Test
    fun `GIVEN a marked installment and another entry on the same day WHEN opening THEN the total counts only the other one`() =
        runTest {
            givenMarkedInstallment(settled = false)
            transactions.upsert(testTransaction("same", date = LocalDate(2026, 6, 10), amountCents = -2_500L))
            val viewModel = viewModel()

            assertEquals(-2_500L, viewModel.dayOf(LocalDate(2026, 6, 10)).totalCents)
        }

    @Test
    fun `GIVEN the to resolve filter WHEN selecting it THEN only pending entries stay and the list is not tied to the month`() =
        runTest {
            val viewModel = viewModel()

            viewModel.selectFilter(StatementFilter.TO_RESOLVE)

            assertEquals(listOf("pending"), viewModel.entryIds())
            assertTrue(!viewModel.content.monthWide)
        }

    @Test
    fun `GIVEN another month WHEN going next THEN the list is empty and the scroll goes to the top`() = runTest {
        val viewModel = viewModel()

        viewModel.nextMonth()

        assertEquals(YearMonth(2026, 7), viewModel.uiState.value.month)
        assertEquals(ScrollTarget.Top, viewModel.content.scroll.target)
        assertTrue(viewModel.content.items.single() is LedgerListItem.Empty)
    }

    @Test
    fun `GIVEN a distant month WHEN choosing it THEN the screen goes straight there at the top`() = runTest {
        val viewModel = viewModel()
        val before = viewModel.content.scroll.id

        viewModel.selectMonth(YearMonth(2026, 3))

        val state = viewModel.uiState.value
        assertEquals(YearMonth(2026, 3), state.month)
        assertEquals(ScrollTarget.Top, state.loaded.scroll.target)
        assertTrue(state.loaded.scroll.id > before)
        assertTrue(state.loaded.items.single() is LedgerListItem.Empty)
    }

    @Test
    fun `GIVEN another month WHEN choosing the current one THEN the entries return and the scroll goes to today`() =
        runTest {
            val viewModel = viewModel()
            viewModel.selectMonth(YearMonth(2027, 1))

            viewModel.selectMonth(YearMonth(2026, 6))

            val state = viewModel.uiState.value
            assertEquals(YearMonth(2026, 6), state.month)
            assertEquals(ScrollTarget.Today, state.loaded.scroll.target)
            assertEquals(setOf("paid", "pending"), viewModel.entryIds().toSet())
        }

    @Test
    fun `GIVEN the chosen month is already shown WHEN choosing it THEN nothing moves`() = runTest {
        val viewModel = viewModel()
        val before = viewModel.uiState.value

        viewModel.selectMonth(YearMonth(2026, 6))

        assertEquals(before, viewModel.uiState.value)
    }

    @Test
    fun `GIVEN a filter and a search WHEN choosing a month THEN both stay like with the arrows`() = runTest {
        val viewModel = viewModel()
        viewModel.selectFilter(StatementFilter.INCOME)
        viewModel.toggleSearch()
        viewModel.setQuery("food")

        viewModel.selectMonth(YearMonth(2025, 11))

        val state = viewModel.uiState.value
        assertEquals(YearMonth(2025, 11), state.month)
        assertEquals(StatementFilter.INCOME, state.filter)
        assertTrue(state.searching)
        assertEquals("food", state.query)
    }

    @Test
    fun `GIVEN two quick choices WHEN the first month loads late THEN the list shows the last month`() = runTest {
        transactions.upsert(testTransaction("may", date = LocalDate(2026, 5, 10), settled = true))
        val viewModel = viewModel()

        viewModel.selectMonth(YearMonth(2026, 7))
        viewModel.selectMonth(YearMonth(2026, 5))

        val state = viewModel.uiState.value
        assertEquals(YearMonth(2026, 5), state.month)
        assertEquals(listOf("may"), viewModel.entryIds())
    }

    @Test
    fun `GIVEN a month away WHEN returning to today THEN month and filter reset and a new scroll is requested`() = runTest {
        val viewModel = viewModel()
        viewModel.nextMonth()
        viewModel.selectFilter(StatementFilter.INCOME)
        val before = viewModel.content.scroll.id

        viewModel.returnToToday()

        val state = viewModel.uiState.value
        assertEquals(YearMonth(2026, 6), state.month)
        assertEquals(StatementFilter.ALL, state.filter)
        assertTrue(state.loaded.scroll.id > before)
        assertEquals(ScrollTarget.Today, state.loaded.scroll.target)
    }

    @Test
    fun `GIVEN a pending entry WHEN paying THEN it is settled and undo makes it pending again`() = runTest {
        val viewModel = viewModel()

        viewModel.payEntry("pending")

        assertEquals(TEST_TODAY, transactions.get("pending")!!.date)
        assertTrue(transactions.get("pending")!!.settled)
        assertEquals(TransactionMessage.MarkedPaid, messenger.shown.single().message)
        messenger.shown.single().undo?.invoke()
        assertFalse(transactions.get("pending")!!.settled)
    }

    @Test
    fun `GIVEN a double tap on pay WHEN the second call arrives THEN there is one toast and undo restores pending`() =
        runTest {
            val viewModel = viewModel()

            viewModel.payEntry("pending")
            viewModel.payEntry("pending")

            assertEquals(1, messenger.shown.size)
            messenger.shown.single().undo?.invoke()
            assertFalse(transactions.get("pending")!!.settled)
        }

    @Test
    fun `GIVEN the current month selected WHEN the month turns THEN the list follows with a scroll to today`() = runTest {
        val viewModel = viewModel()
        val before = viewModel.content.scroll.id

        clock.today = LocalDate(2026, 7, 1)

        val state = viewModel.uiState.value
        assertEquals(YearMonth(2026, 7), state.month)
        assertEquals(ScrollTarget.Today, state.loaded.scroll.target)
        assertTrue(state.loaded.scroll.id > before)
        assertTrue(state.loaded.items.any { it is LedgerListItem.DayHeader && it.today })
    }

    @Test
    fun `GIVEN a month chosen by the person WHEN the month turns THEN the selection stays`() = runTest {
        val viewModel = viewModel()
        viewModel.previousMonth()

        clock.today = LocalDate(2026, 7, 1)

        assertEquals(YearMonth(2026, 5), viewModel.uiState.value.month)
    }

    @Test
    fun `GIVEN a type filter without entries of that type WHEN selecting it THEN the empty text is about the type`() =
        runTest {
            val viewModel = viewModel()

            viewModel.selectFilter(StatementFilter.INCOME)

            assertEquals(LedgerListItem.Empty(EmptyReason.NoIncome), viewModel.content.items.single())
        }

    @Test
    fun `GIVEN a scroll request WHEN it is handled THEN the state keeps the handled id`() = runTest {
        val viewModel = viewModel()
        val id = viewModel.content.scroll.id

        viewModel.scrollHandled(id)
        viewModel.scrollHandled(id - 1)

        assertEquals(id, viewModel.uiState.value.scrollHandled)
    }

    @Test
    fun `GIVEN the month next to the current one WHEN arriving by the arrows THEN the scroll goes to today`() = runTest {
        val viewModel = viewModel()

        viewModel.previousMonth()
        assertEquals(ScrollTarget.Top, viewModel.content.scroll.target)
        viewModel.nextMonth()
        assertEquals(ScrollTarget.Today, viewModel.content.scroll.target)

        viewModel.nextMonth()
        assertEquals(ScrollTarget.Top, viewModel.content.scroll.target)
        viewModel.previousMonth()
        assertEquals(ScrollTarget.Today, viewModel.content.scroll.target)
    }

    @Test
    fun `GIVEN a month change WHEN observing the states THEN the scroll request arrives with the new items`() = runTest {
        val viewModel = viewModel()
        val states = mutableListOf<LedgerUiState>()
        val collecting = backgroundScope.launch(dispatcher) { viewModel.uiState.collect { states += it } }

        viewModel.previousMonth()
        viewModel.nextMonth()

        collecting.cancel()
        val arrivals = states.zipWithNext()
            .filter { (before, after) -> before.content?.scroll?.id != after.content?.scroll?.id }
            .map { it.second }
        assertEquals(listOf(YearMonth(2026, 5), YearMonth(2026, 6)), arrivals.map { it.loaded.month })
        assertEquals(listOf(ScrollTarget.Top, ScrollTarget.Today), arrivals.map { it.loaded.scroll.target })
        assertTrue(states.all { state ->
            val ids = state.content?.items.orEmpty().filterIsInstance<LedgerListItem.Entry>().map { it.entry.id }
            if (state.content?.month == YearMonth(2026, 6)) ids.size == 2 else ids.isEmpty()
        })
    }

    @Test
    fun `GIVEN an empty month WHEN moving to it THEN the items month follows`() = runTest {
        val viewModel = viewModel()
        assertEquals(YearMonth(2026, 6), viewModel.content.month)

        viewModel.nextMonth()

        assertTrue(viewModel.content.items.single() is LedgerListItem.Empty)
        assertEquals(YearMonth(2026, 7), viewModel.content.month)
    }

    @Test
    fun `GIVEN the list shown WHEN paying and undoing or receiving data THEN no new scroll is requested`() = runTest {
        val viewModel = viewModel()
        val before = viewModel.content.scroll.id

        viewModel.payEntry("pending")
        assertEquals(before, viewModel.content.scroll.id)
        messenger.shown.single().undo?.invoke()
        assertEquals(before, viewModel.content.scroll.id)
        transactions.upsert(testTransaction("new"))

        assertTrue("new" in viewModel.entryIds())
        assertEquals(before, viewModel.content.scroll.id)
    }

    private fun LedgerViewModel.logos() = content.items
        .filterIsInstance<LedgerListItem.Entry>().map { it.entry.accountLogoUrl }

    @Test
    fun `GIVEN a catalog that never answers WHEN opening THEN the list is ready with no logo`() = runTest {
        accounts.upsert(testAccount("a").copy(institutionIspb = "60701190"))
        val silent = object : InstitutionRepository {
            override fun observeCatalog(): Flow<InstitutionCatalog> = flow { awaitCancellation() }
        }

        val viewModel = viewModel(silent)

        assertEquals(LedgerStatus.Ready, viewModel.uiState.value.status)
        assertEquals(listOf(null, null), viewModel.logos())
    }

    @Test
    fun `GIVEN the catalog arrives later WHEN it has the logo THEN the entries of that bank get it`() = runTest {
        accounts.upsert(testAccount("a").copy(institutionIspb = "60701190"))
        val institutions = FakeInstitutionRepository()
        val viewModel = viewModel(institutions)

        institutions.catalog.value = InstitutionCatalog.Available(
            listOf(Institution("60701190", 341, "Itau", "Itau Unibanco", "https://logo/itau.png")),
        )

        assertEquals(listOf("https://logo/itau.png", "https://logo/itau.png"), viewModel.logos())
    }

    @Test
    fun `GIVEN a paid entry WHEN marking it pending THEN it is pending and undo restores the exact payment`() = runTest {
        val viewModel = viewModel()

        viewModel.markEntryPending("paid")

        assertFalse(transactions.get("paid")!!.settled)
        assertEquals(listOf(TransactionMessage.MarkedPending), messenger.shown.map { it.message })
        messenger.shown.single().undo?.invoke()
        assertEquals(TEST_TODAY, transactions.get("paid")!!.date)
        assertTrue(transactions.get("paid")!!.settled)
    }

    @Test
    fun `GIVEN a pending entry WHEN marking it pending THEN nothing is written or announced`() = runTest {
        val viewModel = viewModel()

        viewModel.markEntryPending("pending")

        assertFalse(transactions.get("pending")!!.settled)
        assertTrue(messenger.shown.map { it.message }.isEmpty())
    }

    @Test
    fun `GIVEN an entry just paid WHEN a tap asks for pending at once THEN the payment stays`() = runTest {
        val viewModel = viewModel()

        viewModel.payEntry("pending")
        viewModel.markEntryPending("pending")

        assertEquals(TEST_TODAY, transactions.get("pending")!!.date)
        assertTrue(transactions.get("pending")!!.settled)
        assertEquals(1, messenger.shown.size)
        assertEquals(TransactionMessage.MarkedPaid, messenger.shown.map { it.message }.single())
    }

    @Test
    fun `GIVEN an entry just marked pending WHEN a tap asks to pay at once THEN it stays pending`() = runTest {
        val viewModel = viewModel()

        viewModel.markEntryPending("paid")
        viewModel.payEntry("paid")

        assertFalse(transactions.get("paid")!!.settled)
        assertEquals(listOf(TransactionMessage.MarkedPending), messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN an installment paid ahead WHEN marking it pending THEN undo brings the payment back`() = runTest {
        transactions.upsert(testTransaction("ahead", date = LocalDate(2026, 7, 10), settled = true, seriesId = "s").copy(installmentNumber = 2))
        val viewModel = viewModel()

        viewModel.markEntryPending("ahead")

        assertFalse(transactions.get("ahead")!!.settled)
        assertEquals(LocalDate(2026, 7, 10), transactions.get("ahead")?.date)
        messenger.shown.single().undo?.invoke()
        assertEquals(LocalDate(2026, 7, 10), transactions.get("ahead")!!.date)
        assertTrue(transactions.get("ahead")!!.settled)
    }

    @Test
    fun `GIVEN a balance adjustment WHEN marking it pending THEN it fails and stays settled`() = runTest {
        transactions.upsert(transactions.get("paid")!!.copy(id = "adjust", type = TransactionType.ADJUSTMENT))
        val viewModel = viewModel()

        viewModel.markEntryPending("adjust")

        assertEquals(TEST_TODAY, transactions.get("adjust")!!.date)
        assertTrue(transactions.get("adjust")!!.settled)
        assertEquals(listOf(TransactionMessage.Failed), messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN an overdue entry WHEN paying THEN it asks and nothing is written until it is answered`() = runTest {
        transactions.upsert(testTransaction("late", date = LocalDate(2026, 6, 1), settled = false))
        val viewModel = viewModel()

        viewModel.payEntry("late")

        assertEquals("late", viewModel.uiState.value.overduePayment?.id)
        assertFalse(transactions.get("late")!!.settled)
        assertTrue(messenger.shown.isEmpty())

        viewModel.dismissOverduePayment()
        assertNull(viewModel.uiState.value.overduePayment)
        viewModel.confirmOverduePayment(OverduePayment.TODAY)
        assertFalse(transactions.get("late")!!.settled)
    }

    @Test
    fun `GIVEN the date was asked WHEN answering its own date twice THEN it is paid once on that date`() = runTest {
        transactions.upsert(testTransaction("late", date = LocalDate(2026, 6, 1), settled = false))
        val viewModel = viewModel()
        viewModel.payEntry("late")

        viewModel.confirmOverduePayment(OverduePayment.ON_ITS_DATE)
        viewModel.confirmOverduePayment(OverduePayment.TODAY)

        assertNull(viewModel.uiState.value.overduePayment)
        assertEquals(LocalDate(2026, 6, 1), transactions.get("late")?.date)
        assertTrue(transactions.get("late")!!.settled)
        assertEquals(listOf(TransactionMessage.MarkedPaid), messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN the date was asked WHEN answering today THEN it moves to today and undo restores it`() = runTest {
        transactions.upsert(testTransaction("late", date = LocalDate(2026, 6, 1), settled = false))
        val viewModel = viewModel()
        viewModel.payEntry("late")

        viewModel.confirmOverduePayment(OverduePayment.TODAY)

        assertEquals(TEST_TODAY, transactions.get("late")?.date)
        assertTrue(transactions.get("late")!!.settled)
        assertEquals(listOf(TransactionMessage.MarkedPaidToday), messenger.shown.map { it.message })
        messenger.shown.single().undo?.invoke()
        assertEquals(LocalDate(2026, 6, 1), transactions.get("late")?.date)
        assertFalse(transactions.get("late")!!.settled)
    }

    @Test
    fun `GIVEN the date was asked WHEN the entry goes away or stops being overdue THEN the question closes`() = runTest {
        transactions.upsert(testTransaction("late", date = LocalDate(2026, 6, 1), settled = false))
        val viewModel = viewModel()
        viewModel.payEntry("late")
        val late = transactions.get("late")!!

        transactions.upsert(late.copy(date = TEST_TODAY))
        assertNull(viewModel.uiState.value.overduePayment)

        transactions.upsert(late)
        viewModel.payEntry("late")
        assertEquals("late", viewModel.uiState.value.overduePayment?.id)
        transactions.delete("late", TEST_NOW)
        assertNull(viewModel.uiState.value.overduePayment)
    }

    private fun LedgerViewModel.future() = content.items
        .filterIsInstance<LedgerListItem.FutureHeader>().single()

    @Test
    fun `GIVEN past and future results WHEN searching THEN the past is counted and the future stays closed`() = runTest {
        transactions.upsert(testTransaction("ahead", date = LocalDate(2026, 8, 2), settled = false))
        transactions.upsert(testTransaction("left-out", excludedFromTotals = true))
        transactions.upsert(testTransaction("move", type = TransactionType.TRANSFER, categoryId = "food"))
        val viewModel = viewModel()

        viewModel.toggleSearch()
        viewModel.setQuery("food")
        advanceUntilIdle()

        assertEquals(SearchSummary(count = 4, totalCents = -2_000L), viewModel.content.searchSummary)
        assertEquals(LedgerListItem.FutureHeader(count = 1, totalCents = -1_000L, expanded = false), viewModel.future())
        assertFalse("ahead" in viewModel.entryIds())

        val scroll = viewModel.content.scroll
        viewModel.setFutureExpanded(true)

        assertTrue(viewModel.future().expanded)
        assertEquals("ahead", viewModel.entryIds().last())
        assertEquals(scroll, viewModel.content.scroll)
    }

    @Test
    fun `GIVEN only transfers WHEN searching THEN they are counted without a total`() = runTest {
        transactions.delete("paid", TEST_NOW)
        transactions.delete("pending", TEST_NOW)
        transactions.upsert(testTransaction("move", type = TransactionType.TRANSFER, categoryId = "food"))
        transactions.upsert(
            testTransaction(
                "ahead", type = TransactionType.TRANSFER, categoryId = "food", date = LocalDate(2026, 8, 2),
                settled = false,
            ),
        )
        val viewModel = viewModel()

        viewModel.toggleSearch()
        viewModel.setQuery("food")
        advanceUntilIdle()

        assertEquals(SearchSummary(count = 1, totalCents = null), viewModel.content.searchSummary)
        assertEquals(LedgerListItem.FutureHeader(count = 1, totalCents = null, expanded = false), viewModel.future())
    }

    @Test
    fun `GIVEN results that cancel out WHEN searching THEN the total is zero`() = runTest {
        transactions.delete("paid", TEST_NOW)
        transactions.delete("pending", TEST_NOW)
        transactions.upsert(testTransaction("out", amountCents = -500L))
        transactions.upsert(testTransaction("in", type = TransactionType.INCOME, amountCents = 500L))
        val viewModel = viewModel()

        viewModel.toggleSearch()
        viewModel.setQuery("food")
        advanceUntilIdle()

        assertEquals(SearchSummary(count = 2, totalCents = 0L), viewModel.content.searchSummary)
    }

    @Test
    fun `GIVEN only future results WHEN searching THEN they open by themselves and there is no count line`() = runTest {
        transactions.delete("paid", TEST_NOW)
        transactions.delete("pending", TEST_NOW)
        transactions.upsert(testTransaction("ahead", date = LocalDate(2026, 8, 2), settled = false))
        val viewModel = viewModel()

        viewModel.toggleSearch()
        viewModel.setQuery("food")
        advanceUntilIdle()

        assertNull(viewModel.content.searchSummary)
        assertTrue(viewModel.future().expanded)
        assertEquals(listOf("ahead"), viewModel.entryIds())
    }

    private fun LedgerViewModel.selected() = uiState.value.selectedId

    @Test
    fun `GIVEN the list WHEN choosing an entry and then another THEN the second one is chosen`() = runTest {
        val viewModel = viewModel()

        viewModel.selectEntry("paid")
        assertEquals("paid", viewModel.selected())
        viewModel.selectEntry("pending")

        assertEquals("pending", viewModel.selected())
    }

    @Test
    fun `GIVEN a chosen entry WHEN closing another one THEN it stays and closing itself clears it`() = runTest {
        val viewModel = viewModel()
        viewModel.selectEntry("pending")

        viewModel.closeEntry("paid")
        assertEquals("pending", viewModel.selected())
        viewModel.closeEntry("pending")

        assertNull(viewModel.selected())
    }

    @Test
    fun `GIVEN a chosen entry WHEN changing the month THEN the choice is cleared`() = runTest {
        val viewModel = viewModel()
        viewModel.selectEntry("paid")

        viewModel.nextMonth()

        assertNull(viewModel.selected())
        viewModel.previousMonth()
        assertNull(viewModel.selected())
    }

    @Test
    fun `GIVEN a chosen entry WHEN the filter or the search keeps it THEN it stays chosen`() = runTest {
        val viewModel = viewModel()
        viewModel.selectEntry("pending")

        viewModel.selectFilter(StatementFilter.TO_RESOLVE)
        viewModel.toggleSearch()
        viewModel.setQuery("food")
        advanceUntilIdle()

        assertEquals("pending", viewModel.selected())
    }

    @Test
    fun `GIVEN a chosen entry WHEN the filter leaves it out THEN the choice is cleared`() = runTest {
        val viewModel = viewModel()
        viewModel.selectEntry("paid")

        viewModel.selectFilter(StatementFilter.TO_RESOLVE)

        assertNull(viewModel.selected())
    }

    @Test
    fun `GIVEN a chosen entry WHEN the search leaves it out THEN the choice is cleared`() = runTest {
        val viewModel = viewModel()
        viewModel.selectEntry("paid")

        viewModel.toggleSearch()
        viewModel.setQuery("nothing like this")
        advanceUntilIdle()

        assertNull(viewModel.selected())
    }

    @Test
    fun `GIVEN a chosen entry WHEN it is deleted THEN the choice is cleared`() = runTest {
        val viewModel = viewModel()
        viewModel.selectEntry("paid")

        transactions.delete("paid", TEST_NOW)
        advanceUntilIdle()

        assertNull(viewModel.selected())
    }

    @Test
    fun `GIVEN an empty ledger WHEN a return run is bringing entries THEN it loads and keeps the month`() = runTest {
        val emptyAccounts = FakeFinancialAccountRepository()
        val emptyTransactions = FakeFinancialTransactionRepository()
        val syncing = MutableStateFlow(false)
        val viewModel = viewModel(
            accountRepository = emptyAccounts,
            transactionRepository = emptyTransactions,
            resumeSync = syncing,
        )
        viewModel.previousMonth()

        syncing.value = true
        emptyAccounts.upsert(testAccount("a"))
        emptyTransactions.upsert(testTransaction("may", date = LocalDate(2026, 5, 10)))

        assertEquals(LedgerStatus.Loading, viewModel.uiState.value.status)
        assertEquals(YearMonth(2026, 5), viewModel.uiState.value.month)

        syncing.value = false

        assertEquals(LedgerStatus.Ready, viewModel.uiState.value.status)
        assertEquals(YearMonth(2026, 5), viewModel.uiState.value.month)
        assertEquals(listOf("may"), viewModel.entryIds())
    }
}
