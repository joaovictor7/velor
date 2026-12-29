package app.velor.feature.transactions.presentation.ui.edit.viewmodel

import androidx.lifecycle.SavedStateHandle
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.rule.SeriesWrite
import app.velor.core.domain.finance.usecase.ConvertToSeriesUseCase
import app.velor.core.domain.finance.usecase.CreateSeriesUseCase
import app.velor.core.domain.finance.usecase.EditBalanceAdjustmentUseCase
import app.velor.core.domain.finance.usecase.EditSeriesOccurrenceUseCase
import app.velor.core.domain.finance.usecase.GetDefaultEntryAccountUseCase
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.ObserveTagsUseCase
import app.velor.core.domain.finance.usecase.SaveTagUseCase
import app.velor.core.domain.finance.usecase.SaveTransactionUseCase
import app.velor.core.domain.finance.usecase.UndoCreateSeriesUseCase
import app.velor.core.domain.finance.usecase.UndoSaveTransactionUseCase
import app.velor.core.domain.finance.usecase.UndoSeriesChangeUseCase
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.router.navkey.transactions.TransactionEditNavKey
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeInstitutionRepository
import app.velor.core.testing.finance.FakeLedgerReadingRepository
import app.velor.core.testing.finance.FakeTagRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import app.velor.core.testing.finance.SequentialIdGenerator
import app.velor.core.testing.messaging.RecordingMessenger
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.transactions.analytic.screen.TransactionEditScreenAnalytic
import app.velor.feature.transactions.domain.quickentry.GetQuickEntryContextUseCase
import app.velor.feature.transactions.domain.quickentry.InterpretQuickEntryUseCase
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
import kotlin.test.assertNotEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.feature.transactions.presentation.ui.edit.scopeNotice
import app.velor.feature.transactions.presentation.ui.edit.SeriesScopeNotice

class TransactionEditScopeTest : BaseTest() {

    private val accounts = FakeFinancialAccountRepository(
        listOf(testAccount("a", "Alfa"), testAccount("b", "Beta"), testAccount("old", "Antiga", archived = true)),
    )
    private val categories = FakeCategoryRepository(
        listOf(testCategory("food"), testCategory("other", systemKey = "other_expense")),
    )
    private val transactions = FakeFinancialTransactionRepository()
    private val seriesRepository = FakeTransactionSeriesRepository(transactions = transactions)
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val messenger = RecordingMessenger<TransactionMessage>()
    private val institutions = FakeInstitutionRepository()
    private val tags = FakeTagRepository()
    private val ids = SequentialIdGenerator()

    private fun viewModel(
        key: TransactionEditNavKey,
        accounts: FinancialAccountRepository = this.accounts,
        savedState: SavedStateHandle = SavedStateHandle(),
    ) = TransactionEditViewModel(
        key = key,
        analyticSender = analyticSender,
        accounts = accounts,
        categories = categories,
        transactions = transactions,
        institutions = institutions,
        observeLedger = ObserveLedgerUseCase(
            FakeLedgerReadingRepository(accounts, transactions),
            clock,
            Dispatchers.Unconfined,
        ),
        seriesRepository = seriesRepository,
        saveTransaction = SaveTransactionUseCase(transactions, accounts, categories, clock, tags),
        undoSave = UndoSaveTransactionUseCase(transactions, clock),
        createSeries = CreateSeriesUseCase(seriesRepository, accounts, categories, clock, ids, tags),
        undoCreateSeries = UndoCreateSeriesUseCase(seriesRepository, transactions, clock),
        editSeries = EditSeriesOccurrenceUseCase(seriesRepository, transactions, accounts, categories, clock, tags),
        convertToSeries = ConvertToSeriesUseCase(
            seriesRepository, transactions, accounts, categories, clock, SequentialIdGenerator(), tags,
        ),
        editAdjustment = EditBalanceAdjustmentUseCase(transactions, clock),
        undoSeries = UndoSeriesChangeUseCase(seriesRepository, clock),
        formFactory = EntryFormFactory(GetDefaultEntryAccountUseCase(accounts, transactions)),
        observeTags = ObserveTagsUseCase(tags),
        saveTag = SaveTagUseCase(tags, clock, ids),
        messenger = messenger,
        clock = clock,
        ids = ids,
        interpretQuickEntry = InterpretQuickEntryUseCase(),
        quickEntryContext = GetQuickEntryContextUseCase(
            accounts, categories, transactions, clock, Dispatchers.Unconfined,
        ),
        asyncTaskUtils = AsyncTaskUtils(analyticSender, TransactionEditScreenAnalytic),
        savedState = savedState,
    )

    private fun open(
        id: String,
        scope: SeriesScope = SeriesScope.THIS_ONLY,
        accounts: FinancialAccountRepository = this.accounts,
        savedState: SavedStateHandle = SavedStateHandle(),
    ) = viewModel(
        TransactionEditNavKey(transactionId = id, editsSeries = true),
        accounts = accounts,
        savedState = savedState,
    ).also { if (scope != SeriesScope.THIS_ONLY) it.selectScope(scope) }

    private fun installment(number: Int, settled: Boolean, account: String = "a") = testTransaction(
        "i$number", accountId = account, amountCents = -3_000L, seriesId = "i", settled = settled,
        date = LocalDate(2026, 4 + number, 10),
    ).copy(occurrenceMonth = null, installmentNumber = number)

    private suspend fun seed(vararg rows: FinancialTransaction) {
        val series = TransactionSeries(
            id = "i", kind = SeriesKind.INSTALLMENT, accountId = "a", categoryId = "food",
            amountCents = rows.sumOf { it.amountCents }, installments = rows.size, startDate = rows.first().date,
            dayOfMonth = 10, createdAt = TEST_NOW, updatedAt = TEST_NOW,
        )
        seriesRepository.apply(SeriesWrite(series = series, upserts = rows.toList(), at = TEST_NOW))
    }

    private suspend fun seedPaid(vararg settled: Boolean) =
        seed(*settled.mapIndexed { index, paid -> installment(index + 1, paid) }.toTypedArray())

    private suspend fun rows() = transactions.getBySeries("i").sortedBy { it.id }

    private fun TransactionEditViewModel.type(digits: String) =
        digits.forEach { typeKey("$it") }

    private val TransactionEditViewModel.state get() = uiState.value

    private val TransactionEditViewModel.scope get() = state.series?.scope

    private fun TransactionEditViewModel.available() =
        state.series?.reaches?.filter { it.available }?.map { it.scope }

    @Test
    fun `GIVEN a series WHEN opened and no scope is chosen THEN it is only this and clean`() = runTest {
        seedPaid(false, false)

        val viewModel = open("i2")

        assertEquals(SeriesScope.THIS_ONLY, viewModel.scope)
        assertFalse(viewModel.state.dirty)
    }

    private suspend fun seedOpenMonthlyPaid() {
        val rows = listOf(5, 6).map { month ->
            testTransaction("m$month", seriesId = "m", settled = true, date = LocalDate(2026, month, 10))
                .copy(occurrenceMonth = YearMonth(2026, month))
        }
        val series = TransactionSeries(
            id = "m", kind = SeriesKind.MONTHLY, accountId = "a", categoryId = "food", amountCents = -1_000L,
            startDate = rows.first().date, dayOfMonth = 10, createdAt = TEST_NOW, updatedAt = TEST_NOW,
        )
        seriesRepository.apply(SeriesWrite(series = series, upserts = rows, at = TEST_NOW))
    }

    @Test
    fun `GIVEN an open monthly all paid WHEN moving the account of all THEN only the series takes it`() = runTest {
        seedOpenMonthlyPaid()
        val before = transactions.getBySeries("m")
        val viewModel = open("m6", SeriesScope.WHOLE_SERIES)
        assertFalse(viewModel.state.protectedLocked)

        viewModel.selectAccount("b")
        viewModel.save()

        assertEquals("b", seriesRepository.stored.single().accountId)
        assertEquals(before, transactions.getBySeries("m"))
    }

    @Test
    fun `GIVEN an open monthly all paid WHEN the last reaches the next ones THEN the notice says they change`() =
        runTest {
            seedOpenMonthlyPaid()

            val viewModel = open("m6", SeriesScope.THIS_AND_NEXT)

            assertEquals(SeriesScope.THIS_AND_NEXT, viewModel.scope)
            assertEquals(SeriesScopeNotice.PaidChangesNext, viewModel.state.series?.scopeNotice())
        }

    @Test
    fun `GIVEN the ends of a purchase WHEN opened THEN an unavailable scope cannot be selected`() = runTest {
        seedPaid(false, false, false)

        val first = open("i1", SeriesScope.THIS_AND_NEXT)
        first.selectScope(SeriesScope.THIS_AND_PREVIOUS)
        val last = open("i3", SeriesScope.THIS_AND_PREVIOUS)
        last.selectScope(SeriesScope.THIS_AND_NEXT)

        assertEquals(SeriesScope.entries - SeriesScope.THIS_AND_PREVIOUS, first.available())
        assertEquals(SeriesScope.THIS_AND_NEXT, first.scope)
        assertEquals(SeriesScope.entries - SeriesScope.THIS_AND_NEXT, last.available())
        assertEquals(SeriesScope.THIS_AND_PREVIOUS, last.scope)
        assertEquals(SeriesScope.entries.toList(), open("i2").available())
    }

    private suspend fun noticeOf(id: String, scope: SeriesScope, vararg settled: Boolean): SeriesScopeNotice? {
        seedPaid(*settled)
        val viewModel = open(id, scope)
        assertEquals(scope, viewModel.scope)
        return viewModel.state.series?.scopeNotice()
    }

    @Test
    fun `GIVEN each mix of paid and pending WHEN a scope is chosen THEN the notice matches`() = runTest {
        val next = SeriesScope.THIS_AND_NEXT
        val previous = SeriesScope.THIS_AND_PREVIOUS
        val all = SeriesScope.WHOLE_SERIES

        assertEquals(SeriesScopeNotice.OthersStay, noticeOf("i1", SeriesScope.THIS_ONLY, true, false, false))
        assertEquals(SeriesScopeNotice.AllPaid, noticeOf("i2", all, true, true, true))
        assertEquals(SeriesScopeNotice.PaidChangesNext, noticeOf("i1", next, true, false, false))
        assertEquals(SeriesScopeNotice.PaidChangesPending, noticeOf("i1", next, true, true, false))
        assertEquals(SeriesScopeNotice.PaidChangesPending, noticeOf("i1", all, true, false, false))
        assertEquals(SeriesScopeNotice.PaidStay, noticeOf("i2", previous, false, true, false))
        assertEquals(SeriesScopeNotice.PaidStay, noticeOf("i2", all, true, false, false))
        assertEquals(SeriesScopeNotice.Reach, noticeOf("i2", next, true, false, false))
    }

    @Test
    fun `GIVEN typed values WHEN the scope is locked and unlocked THEN they are hidden and come back`() = runTest {
        seedPaid(false, true, true)
        val viewModel = open("i2", SeriesScope.WHOLE_SERIES)
        viewModel.type("5000")
        viewModel.selectAccount("b")
        viewModel.selectDayOfMonth(20)

        viewModel.selectScope(SeriesScope.THIS_AND_NEXT)

        assertTrue(viewModel.state.protectedLocked)
        assertEquals(3_000L, viewModel.state.shownForm.amount.magnitudeCents)
        assertEquals("a", viewModel.state.shownForm.accountId)
        assertEquals(10, viewModel.state.shownForm.dayOfMonth)

        viewModel.selectScope(SeriesScope.WHOLE_SERIES)

        assertEquals(5_000L, viewModel.state.shownForm.amount.magnitudeCents)
        assertEquals("b", viewModel.state.shownForm.accountId)
        assertEquals(20, viewModel.state.shownForm.dayOfMonth)
    }

    @Test
    fun `GIVEN typed values WHEN saving on a locked scope THEN only the rest is written`() = runTest {
        seedPaid(true, true)
        val viewModel = open("i1")
        viewModel.type("5000")
        viewModel.selectAccount("b")
        viewModel.selectScope(SeriesScope.WHOLE_SERIES)
        viewModel.setDescription("fixed")

        viewModel.save()

        assertTrue(rows().all { it.description == "fixed" && it.amountCents == -3_000L && it.accountId == "a" })
        assertEquals("a", seriesRepository.stored.single().accountId)
    }

    @Test
    fun `GIVEN day 31 chosen in a short month WHEN going to only this and back THEN the day stays`() = runTest {
        seed(installment(1, settled = false).copy(date = LocalDate(2026, 6, 30)), installment(2, settled = false))
        val viewModel = open("i1", SeriesScope.THIS_AND_NEXT)
        viewModel.selectDayOfMonth(31)

        viewModel.selectScope(SeriesScope.THIS_ONLY)

        assertEquals(LocalDate(2026, 6, 30), viewModel.state.form.date)
        assertFalse(viewModel.state.dirty)
        viewModel.requestClose()
        assertFalse(viewModel.state.formStatus.discardConfirmVisible)
        assertTrue(viewModel.state.formStatus.closed)

        val again = open("i1", SeriesScope.THIS_AND_NEXT)
        again.selectDayOfMonth(31)
        again.selectScope(SeriesScope.THIS_ONLY)
        again.selectScope(SeriesScope.THIS_AND_NEXT)
        assertEquals(31, again.state.form.dayOfMonth)
        again.save()
        assertEquals(31, seriesRepository.stored.single().dayOfMonth)
    }

    @Test
    fun `GIVEN only a new month or payment in only this WHEN saving a batch THEN nothing is written`() = runTest {
        listOf<TransactionEditViewModel.() -> Unit>(
            { setDate(LocalDate(2026, 7, 10)) },
            { setSettled(true) },
        ).forEach { change ->
            seedPaid(false, false)
            val before = rows()
            val viewModel = open("i2")
            viewModel.change()
            viewModel.selectScope(SeriesScope.WHOLE_SERIES)

            viewModel.save()

            assertEquals(before, rows())
            assertTrue(messenger.shown.isEmpty())
            assertTrue(viewModel.state.formStatus.closed)
        }
    }

    private suspend fun seedDivergent() = seed(
        installment(1, settled = false, account = "b").copy(categoryId = "other", date = LocalDate(2026, 5, 20)),
        installment(2, settled = false),
    )

    @Test
    fun `GIVEN values equal to the opened one WHEN touched in a batch THEN they reach the whole scope`() = runTest {
        seedDivergent()
        val viewModel = open("i2", SeriesScope.WHOLE_SERIES)

        viewModel.selectAccount("a")
        viewModel.selectCategory("food")
        viewModel.selectDayOfMonth(10)
        viewModel.save()

        val other = rows().first()
        assertEquals("a", other.accountId)
        assertEquals("food", other.categoryId)
        assertEquals(LocalDate(2026, 5, 10), other.date)
    }

    @Test
    fun `GIVEN nothing touched WHEN saving the whole series THEN nothing is written`() = runTest {
        seedDivergent()
        val before = rows()
        val viewModel = open("i2", SeriesScope.WHOLE_SERIES)

        viewModel.save()

        assertEquals(before, rows())
        assertTrue(messenger.shown.isEmpty())
    }

    @Test
    fun `GIVEN account and category touched in only this WHEN going to a batch THEN they apply`() = runTest {
        seedDivergent()
        val viewModel = open("i2")
        viewModel.selectAccount("b")
        viewModel.selectAccount("a")
        viewModel.selectCategory("food")

        viewModel.selectScope(SeriesScope.WHOLE_SERIES)
        viewModel.save()

        val other = rows().first()
        assertEquals("a", other.accountId)
        assertEquals("food", other.categoryId)
        assertEquals(LocalDate(2026, 5, 20), other.date)
    }

    @Test
    fun `GIVEN a day chosen in a batch WHEN the date is put back in only this THEN the day is not applied`() = runTest {
        seedDivergent()
        val viewModel = open("i2", SeriesScope.WHOLE_SERIES)
        viewModel.selectDayOfMonth(25)
        viewModel.selectScope(SeriesScope.THIS_ONLY)
        viewModel.setDate(LocalDate(2026, 6, 10))
        viewModel.selectScope(SeriesScope.WHOLE_SERIES)

        viewModel.save()

        assertEquals(LocalDate(2026, 5, 20), rows().first().date)
        assertEquals(LocalDate(2026, 6, 10), rows().last().date)
    }

    @Test
    fun `GIVEN only the scope changed WHEN closing THEN it does not ask`() = runTest {
        seedPaid(false, false)
        val viewModel = open("i2", SeriesScope.WHOLE_SERIES)

        assertFalse(viewModel.state.dirty)
        viewModel.requestClose()

        assertFalse(viewModel.state.formStatus.discardConfirmVisible)
        assertTrue(viewModel.state.formStatus.closed)
    }

    private fun SavedStateHandle.draft() = assertNotNull(get<String>("entry_draft"))

    @Test
    fun `GIVEN a draft of a batch WHEN it comes back THEN the scope and the choices return`() = runTest {
        seedDivergent()
        val savedState = SavedStateHandle()
        open("i2", SeriesScope.WHOLE_SERIES, savedState = savedState).selectAccount("a")

        val restored = viewModel(
            TransactionEditNavKey(transactionId = "i2", editsSeries = true),
            savedState = SavedStateHandle(mapOf("entry_draft" to savedState.draft())),
        )

        assertEquals(SeriesScope.WHOLE_SERIES, restored.scope)
        assertEquals(setOf(SeriesField.Account), restored.state.form.chosenForSeries)
    }

    @Test
    fun `GIVEN a draft without scope and choices WHEN it comes back THEN it opens in only this`() = runTest {
        seedDivergent()
        val savedState = SavedStateHandle()
        val viewModel = open("i2", SeriesScope.WHOLE_SERIES, savedState = savedState)
        viewModel.selectAccount("a")
        viewModel.setDescription("kept")
        val stored = savedState.draft()
        val old = stored.replace(Regex(""","chosenForSeries":\[[^\]]*]|,"scope":"[A-Z_]+\""""), "")
        assertNotEquals(stored, old)

        val restored = viewModel(
            TransactionEditNavKey(transactionId = "i2", editsSeries = true),
            savedState = SavedStateHandle(mapOf("entry_draft" to old)),
        )

        assertEquals(SeriesScope.THIS_ONLY, restored.scope)
        assertEquals("kept", restored.state.form.description)
        assertTrue(restored.state.form.chosenForSeries.isEmpty())
    }

    private fun openingOn(id: String, date: LocalDate) = FakeFinancialAccountRepository(
        listOf(testAccount("a", "Alfa"), testAccount(id, "Nova").copy(openingDate = date)),
    )

    @Test
    fun `GIVEN a new account WHEN an earlier pending one predates it THEN the batch warns unless it is paid`() =
        runTest {
            val opening = LocalDate(2026, 5, 15)
            seedPaid(false, false)
            val warned = open("i2", SeriesScope.THIS_AND_PREVIOUS, accounts = openingOn("late", opening))
            warned.selectAccount("late")

            assertEquals(opening, warned.state.dateBeforeAccountOpening)

            seedPaid(true, false)
            val quiet = open("i1", SeriesScope.WHOLE_SERIES, accounts = openingOn("late", opening))
            quiet.selectAccount("late")

            assertNull(quiet.state.dateBeforeAccountOpening)
        }

    @Test
    fun `GIVEN entries on different accounts WHEN only the day changes THEN each one is checked on its own`() =
        runTest {
            val opening = LocalDate(2026, 6, 8)
            seed(installment(1, settled = false), installment(2, settled = false, account = "late"))
            val viewModel = open("i1", SeriesScope.WHOLE_SERIES, accounts = openingOn("late", opening))
            assertNull(viewModel.state.dateBeforeAccountOpening)

            viewModel.selectDayOfMonth(5)

            assertEquals(opening, viewModel.state.dateBeforeAccountOpening)
        }

    @Test
    fun `GIVEN a move to a statement account WHEN the scope changes THEN the count follows`() = runTest {
        val card = testAccount("card", "Cartao")
            .copy(settleInstallmentsFrom = LocalDate(2026, 5, 1), statementClosingDay = 31)
        val withCard = FakeFinancialAccountRepository(listOf(testAccount("a", "Alfa"), card))
        seedPaid(false, false, false)
        val viewModel = open("i2", SeriesScope.WHOLE_SERIES, accounts = withCard)
        viewModel.selectAccount("card")
        val whole = viewModel.state.statementMoves

        viewModel.selectScope(SeriesScope.THIS_AND_NEXT)
        val next = viewModel.state.statementMoves
        viewModel.selectScope(SeriesScope.THIS_AND_PREVIOUS)
        val previous = viewModel.state.statementMoves

        assertEquals(listOf(2, 1, 2), listOf(whole, next, previous))
    }
}
