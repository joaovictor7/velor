package app.velor.feature.transactions.presentation.ui.detail.viewmodel

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.designsystem.component.ledger.LedgerEntryStatus
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.rule.SeriesWrite
import app.velor.core.domain.finance.usecase.DeleteSeriesOccurrenceUseCase
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.ObserveTagsUseCase
import app.velor.core.domain.finance.usecase.OverduePayment
import app.velor.core.domain.finance.usecase.ReturnToStatementUseCase
import app.velor.core.domain.finance.usecase.SetTransactionSettledUseCase
import app.velor.core.domain.finance.usecase.StopSeriesRepeatingUseCase
import app.velor.core.domain.finance.usecase.UndoSaveTransactionUseCase
import app.velor.core.domain.finance.usecase.UndoSeriesChangeUseCase
import app.velor.core.router.enums.NavigationMode
import app.velor.core.router.navkey.settings.SyncNavKey
import app.velor.core.router.navkey.tags.TagReportNavKey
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
import app.velor.feature.transactions.analytic.screen.TransactionDetailScreenAnalytic
import app.velor.feature.transactions.presentation.TEST_NOW
import app.velor.feature.transactions.presentation.TEST_TODAY
import app.velor.feature.transactions.presentation.message.TransactionMessage
import app.velor.feature.transactions.presentation.testAccount
import app.velor.feature.transactions.presentation.testCategory
import app.velor.feature.transactions.presentation.testTransaction
import app.velor.feature.transactions.presentation.ui.series.SeriesAction
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.yearMonth

class TransactionDetailViewModelTest : BaseTest() {

    private val accounts = FakeFinancialAccountRepository(listOf(testAccount("a")))
    private val categories = FakeCategoryRepository(listOf(testCategory("food")))
    private val transactions = FakeFinancialTransactionRepository(
        listOf(
            testTransaction("simple", settled = false),
            testTransaction("series", seriesId = "p"),
            testTransaction("m1", seriesId = "s", settled = false),
            testTransaction("m2", seriesId = "s", settled = false)
                .copy(occurrenceMonth = YearMonth(2026, 7), date = TEST_TODAY.plus(1, DateTimeUnit.MONTH)),
        ),
    )
    private val seriesRepository = FakeTransactionSeriesRepository(
        initial = listOf(
            TransactionSeries(
                id = "s", kind = SeriesKind.MONTHLY, accountId = "a", categoryId = "food", amountCents = -1_000L,
                startDate = TEST_TODAY, createdAt = TEST_NOW, updatedAt = TEST_NOW,
            ),
        ),
        transactions = transactions,
    )
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val messenger = RecordingMessenger<TransactionMessage>()
    private val dispatcher = UnconfinedTestDispatcher()
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)

    private val tags = FakeTagRepository()

    private val readings = FakeLedgerReadingRepository(accounts, transactions)

    private fun viewModel(
        id: String,
        repository: FinancialTransactionRepository = transactions,
    ) = TransactionDetailViewModel(
        transactionId = id,
        analyticSender = analyticSender,
        observeLedger = ObserveLedgerUseCase(readings, clock, dispatcher),
        categories = categories,
        series = seriesRepository,
        institutions = FakeInstitutionRepository(),
        observeTags = ObserveTagsUseCase(tags),
        transactions = repository,
        setSettled = SetTransactionSettledUseCase(transactions, accounts, seriesRepository, clock),
        putBackOnStatement = ReturnToStatementUseCase(transactions, accounts, seriesRepository, clock),
        undoSave = UndoSaveTransactionUseCase(transactions, clock),
        deleteSeries = DeleteSeriesOccurrenceUseCase(seriesRepository, transactions, accounts, clock),
        stopSeries = StopSeriesRepeatingUseCase(seriesRepository, transactions, accounts, clock),
        undoSeries = UndoSeriesChangeUseCase(seriesRepository, clock),
        messenger = messenger,
        clock = clock,
        ids = SequentialIdGenerator(),
        computation = dispatcher,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, TransactionDetailScreenAnalytic),
    )

    @Test
    fun `GIVEN a simple entry WHEN opening THEN it can be edited and a series entry cannot`() = runTest {
        assertTrue(viewModel("simple").uiState.value.entry?.simple == true)
        assertFalse(viewModel("series").uiState.value.entry?.simple == true)
    }

    @Test
    fun `GIVEN an entry not sent yet WHEN opening THEN it is flagged and the link opens the sync screen`() = runTest {
        readings.unsentTransactionIds.value = setOf("simple")
        val viewModel = viewModel("simple")
        val events = mutableListOf<TransactionDetailUiEvent>()
        val job = launch(dispatcher) { viewModel.uiEvent.collect { events += it } }

        viewModel.openSync()

        job.cancel()
        assertTrue(viewModel.uiState.value.entry?.unsent == true)
        assertEquals(SyncNavKey, (events.single() as TransactionDetailUiEvent.NavigateTo).navigationModel.navKey)
        assertFalse(viewModel("series").uiState.value.entry?.unsent == true)
    }

    @Test
    fun `GIVEN a missing entry WHEN opening THEN the state is not found`() = runTest {
        assertEquals(DetailStatus.NotFound, viewModel("none").uiState.value.status)
    }

    @Test
    fun `GIVEN a pending entry WHEN toggling paid THEN it is paid and the screen closes`() = runTest {
        val viewModel = viewModel("simple")

        viewModel.togglePaid()

        assertTrue(transactions.get("simple")!!.settled)
        assertTrue(viewModel.uiState.value.closed)
        assertEquals(TransactionMessage.MarkedPaid, messenger.shown.single().message)
    }

    @Test
    fun `GIVEN a simple entry WHEN deleting THEN it closes and undo restores it`() = runTest {
        val viewModel = viewModel("simple")

        viewModel.delete()

        assertNull(transactions.get("simple"))
        assertTrue(viewModel.uiState.value.closed)
        messenger.shown.single().undo?.invoke()
        assertNotNull(transactions.get("simple"))
    }

    @Test
    fun `GIVEN a series entry WHEN deleting THEN nothing happens`() = runTest {
        val viewModel = viewModel("series")

        viewModel.delete()

        assertNotNull(transactions.get("series"))
        assertFalse(viewModel.uiState.value.closed)
    }

    private suspend fun settlingInstallment(settled: Boolean) {
        accounts.upsert(testAccount("a").copy(settleInstallmentsFrom = LocalDate(2026, 6, 1), statementClosingDay = 10))
        transactions.upsert(testTransaction("inst", seriesId = "s", settled = settled).copy(installmentNumber = 1))
    }

    @Test
    fun `GIVEN an installment paid by hand on a settling account WHEN marking pending THEN it is really pending`() =
        runTest {
            settlingInstallment(true)
            val viewModel = viewModel("inst")

            viewModel.togglePaid()

            assertEquals(TransactionMessage.MarkedPending, messenger.shown.single().message)
            assertEquals(LedgerEntryStatus.Pending, viewModel.uiState.value.entry?.status)
        }

    @Test
    fun `GIVEN an installment on the statement WHEN taking it off THEN it becomes pending with its own message`() =
        runTest {
            settlingInstallment(false)
            val viewModel = viewModel("inst")
            assertEquals(LedgerEntryStatus.OnInvoice, viewModel.uiState.value.entry?.status)

            viewModel.togglePaid()

            assertEquals(TransactionMessage.TakenOffStatement, messenger.shown.single().message)
            assertEquals(LedgerEntryStatus.Pending, viewModel.uiState.value.entry?.status)
        }

    @Test
    fun `GIVEN a pending series entry WHEN opening THEN the impact counts it and the next one`() = runTest {
        val state = viewModel("m1").uiState.value

        assertEquals(2, state.impact?.changeable)
        assertTrue(state.impact?.thisOnly == true)
        assertTrue(state.canChangeSeries)
    }

    @Test
    fun `GIVEN a paid series entry with nothing pending after WHEN editing and deleting THEN nothing opens`() = runTest {
        val viewModel = viewModel("series")

        viewModel.edit()
        viewModel.delete()

        assertNull(viewModel.uiState.value.sheet)
    }

    @Test
    fun `GIVEN a series entry WHEN editing THEN it opens the series form with no sheet`() = runTest {
        val viewModel = viewModel("m1")
        val events = mutableListOf<TransactionDetailUiEvent>()
        val job = launch(dispatcher) { viewModel.uiEvent.collect { events += it } }

        viewModel.edit()

        job.cancel()
        assertNull(viewModel.uiState.value.sheet)
        val navigation = (events.single() as TransactionDetailUiEvent.NavigateTo).navigationModel
        val key = navigation.navKey as TransactionEditNavKey
        assertEquals("m1", key.transactionId)
        assertTrue(key.editsSeries)
    }

    private suspend fun seedLastInstallment() {
        val rows = (1..2).map { number ->
            testTransaction(
                "i$number", amountCents = -3_000L, seriesId = "i",
                settled = number == 1,
            ).copy(occurrenceMonth = null, installmentNumber = number, date = TEST_TODAY.plus(number - 1, DateTimeUnit.MONTH))
        }
        val series = TransactionSeries(
            id = "i", kind = SeriesKind.INSTALLMENT, accountId = "a", categoryId = "food", amountCents = -6_000L,
            installments = 2, startDate = TEST_TODAY, createdAt = TEST_NOW, updatedAt = TEST_NOW,
        )
        seriesRepository.apply(SeriesWrite(series = series, upserts = rows, at = TEST_NOW))
    }

    @Test
    fun `GIVEN the last pending installment WHEN editing THEN it opens the same series form`() = runTest {
        seedLastInstallment()
        val viewModel = viewModel("i2")
        val events = mutableListOf<TransactionDetailUiEvent>()
        val job = launch(dispatcher) { viewModel.uiEvent.collect { events += it } }

        viewModel.edit()

        job.cancel()
        assertNull(viewModel.uiState.value.sheet)
        val navigation = (events.single() as TransactionDetailUiEvent.NavigateTo).navigationModel
        assertTrue((navigation.navKey as TransactionEditNavKey).editsSeries)
    }

    @Test
    fun `GIVEN a paid installment WHEN editing THEN it opens the same series form`() = runTest {
        seedLastInstallment()
        val viewModel = viewModel("i1")
        val events = mutableListOf<TransactionDetailUiEvent>()
        val job = launch(dispatcher) { viewModel.uiEvent.collect { events += it } }

        viewModel.edit()

        job.cancel()
        assertNull(viewModel.uiState.value.sheet)
        val navigation = (events.single() as TransactionDetailUiEvent.NavigateTo).navigationModel
        assertTrue((navigation.navKey as TransactionEditNavKey).editsSeries)
    }

    @Test
    fun `GIVEN the detail WHEN editing or duplicating or opening the sync THEN each one replaces the detail`() = runTest {
        val viewModel = viewModel("simple")
        val events = mutableListOf<TransactionDetailUiEvent>()
        val job = launch(dispatcher) { viewModel.uiEvent.collect { events += it } }

        viewModel.edit()
        viewModel.duplicate()
        viewModel.openSync()

        job.cancel()
        assertEquals(
            List(3) { NavigationMode.REMOVE_CURRENT_SCREEN },
            events.map { (it as TransactionDetailUiEvent.NavigateTo).navigationModel.navigationMode },
        )
    }

    @Test
    fun `GIVEN a balance adjustment WHEN editing THEN the form opens for it`() = runTest {
        transactions.upsert(
            testTransaction("adj", categoryId = null, amountCents = 5_000L, type = TransactionType.ADJUSTMENT),
        )
        val viewModel = viewModel("adj")
        val events = mutableListOf<TransactionDetailUiEvent>()
        val job = launch(dispatcher) { viewModel.uiEvent.collect { events += it } }

        viewModel.edit()

        job.cancel()
        val navigation = (events.single() as TransactionDetailUiEvent.NavigateTo).navigationModel
        assertEquals("adj", (navigation.navKey as TransactionEditNavKey).transactionId)
    }

    @Test
    fun `GIVEN a series entry WHEN deleting only this THEN it closes and undo brings it back`() = runTest {
        val viewModel = viewModel("m1")
        viewModel.delete()
        assertEquals(SeriesAction.Delete, viewModel.uiState.value.sheet)

        viewModel.selectScope(SeriesScope.THIS_ONLY)

        assertNull(transactions.get("m1"))
        assertNotNull(transactions.get("m2"))
        assertTrue(viewModel.uiState.value.closed)
        assertEquals(TransactionMessage.Deleted, messenger.shown.single().message)
        messenger.shown.single().undo?.invoke()
        assertNotNull(transactions.get("m1"))
    }

    @Test
    fun `GIVEN a series entry WHEN deleting this and the next THEN the series goes and undo restores it`() = runTest {
        val viewModel = viewModel("m1")
        viewModel.delete()

        viewModel.selectScope(SeriesScope.THIS_AND_NEXT)

        assertNull(transactions.get("m1"))
        assertNull(transactions.get("m2"))
        assertTrue(seriesRepository.stored.isEmpty())
        assertEquals(TransactionMessage.SeriesDeleted, messenger.shown.single().message)
        messenger.shown.single().undo?.invoke()
        assertNotNull(transactions.get("m1"))
        assertNotNull(transactions.get("m2"))
        assertNull(seriesRepository.stored.single().endDate)
    }

    private suspend fun addPaidMember() {
        transactions.upsert(
            testTransaction("m0", seriesId = "s", settled = true)
                .copy(occurrenceMonth = YearMonth(2026, 5), date = TEST_TODAY.minus(1, DateTimeUnit.MONTH)),
        )
    }

    @Test
    fun `GIVEN a paid series entry WHEN opening THEN it can be edited and deleted as a whole`() = runTest {
        addPaidMember()
        val viewModel = viewModel("m0")

        val state = viewModel.uiState.value
        assertFalse(state.impact?.thisOnly == true)
        assertTrue(state.canChangeSeries)
        assertEquals(1, state.impact?.seriesSettled)
        viewModel.edit()
        assertNull(viewModel.uiState.value.sheet)
        assertFalse(viewModel.uiState.value.closed)
    }

    @Test
    fun `GIVEN a paid series entry WHEN deleting only this THEN nothing is deleted`() = runTest {
        addPaidMember()
        val viewModel = viewModel("m0")
        viewModel.delete()

        viewModel.selectScope(SeriesScope.THIS_ONLY)

        assertEquals(SeriesAction.Delete, viewModel.uiState.value.sheet)
        assertNotNull(transactions.get("m0"))
        assertTrue(messenger.shown.isEmpty())
    }

    @Test
    fun `GIVEN a paid series entry WHEN choosing the whole series THEN it asks first and cancelling changes nothing`() =
        runTest {
            addPaidMember()
            val viewModel = viewModel("m0")
            viewModel.delete()

            viewModel.selectScope(SeriesScope.WHOLE_SERIES)

            assertNull(viewModel.uiState.value.sheet)
            assertTrue(viewModel.uiState.value.confirmDeleteAll)
            assertNotNull(transactions.get("m0"))
            viewModel.dismissDeleteAll()
            assertFalse(viewModel.uiState.value.confirmDeleteAll)
            assertNotNull(transactions.get("m0"))
            assertTrue(messenger.shown.isEmpty())
        }

    @Test
    fun `GIVEN the confirmation WHEN confirming THEN the whole series goes and undo brings paid ones back`() = runTest {
        addPaidMember()
        val before = transactions.get("m0")
        val viewModel = viewModel("m0")
        viewModel.delete()
        viewModel.selectScope(SeriesScope.WHOLE_SERIES)

        viewModel.confirmDeleteAll()

        listOf("m0", "m1", "m2").forEach { assertNull(transactions.get(it)) }
        assertTrue(seriesRepository.stored.isEmpty())
        assertTrue(viewModel.uiState.value.closed)
        assertEquals(TransactionMessage.SeriesDeleted, messenger.shown.single().message)
        messenger.shown.single().undo?.invoke()
        assertEquals(before?.date to before?.settled, transactions.get("m0")?.date to transactions.get("m0")?.settled)
        assertNotNull(transactions.get("m2"))
        assertEquals(1, seriesRepository.stored.size)
    }

    @Test
    fun `GIVEN no sheet WHEN choosing the whole series or confirming THEN nothing happens`() = runTest {
        val viewModel = viewModel("m1")

        viewModel.selectScope(SeriesScope.WHOLE_SERIES)
        viewModel.confirmDeleteAll()

        assertFalse(viewModel.uiState.value.confirmDeleteAll)
        assertNotNull(transactions.get("m1"))
    }

    @Test
    fun `GIVEN the delete sheet WHEN choosing this and the previous THEN nothing happens`() = runTest {
        val viewModel = viewModel("m1")
        viewModel.delete()

        viewModel.selectScope(SeriesScope.THIS_AND_PREVIOUS)

        assertEquals(SeriesAction.Delete, viewModel.uiState.value.sheet)
        assertFalse(viewModel.uiState.value.confirmDeleteAll)
    }

    @Test
    fun `GIVEN a monthly entry WHEN stopping THEN the next ones go and undo restores them and the open end`() = runTest {
        val viewModel = viewModel("m1")
        viewModel.stopRepeating()
        assertEquals(SeriesAction.Stop, viewModel.uiState.value.sheet)

        viewModel.selectScope(SeriesScope.THIS_AND_NEXT)

        assertNotNull(transactions.get("m1"))
        assertNull(transactions.get("m2"))
        assertNotNull(seriesRepository.stored.single().endDate)
        assertEquals(TransactionMessage.SeriesStopped, messenger.shown.single().message)
        messenger.shown.single().undo?.invoke()
        assertNotNull(transactions.get("m2"))
        assertNull(seriesRepository.stored.single().endDate)
    }

    @Test
    fun `GIVEN a simple entry WHEN stopping THEN nothing opens`() = runTest {
        val viewModel = viewModel("simple")

        viewModel.stopRepeating()

        assertNull(viewModel.uiState.value.sheet)
    }

    private suspend fun givenLate() {
        transactions.upsert(testTransaction("late", date = LocalDate(2026, 6, 1), settled = false))
    }

    @Test
    fun `GIVEN an overdue entry WHEN toggling paid THEN it asks and dismissing writes nothing`() = runTest {
        givenLate()
        val viewModel = viewModel("late")

        viewModel.togglePaid()

        assertEquals("late", viewModel.uiState.value.overduePayment?.id)
        assertFalse(viewModel.uiState.value.closed)
        assertTrue(messenger.shown.isEmpty())
        viewModel.dismissOverduePayment()
        viewModel.confirmOverduePayment(OverduePayment.TODAY)
        assertNull(viewModel.uiState.value.overduePayment)
        assertFalse(transactions.get("late")!!.settled)
    }

    @Test
    fun `GIVEN the date was asked WHEN answering its own date twice THEN it is paid once and the screen closes`() =
        runTest {
            givenLate()
            val viewModel = viewModel("late")
            viewModel.togglePaid()

            viewModel.confirmOverduePayment(OverduePayment.ON_ITS_DATE)
            viewModel.confirmOverduePayment(OverduePayment.TODAY)

            assertEquals(LocalDate(2026, 6, 1), transactions.get("late")?.date)
            assertTrue(transactions.get("late")!!.settled)
            assertEquals(listOf(TransactionMessage.MarkedPaid), messenger.shown.map { it.message })
            assertTrue(viewModel.uiState.value.closed)
        }

    @Test
    fun `GIVEN the date was asked WHEN answering today THEN it moves to today and undo restores it`() = runTest {
        givenLate()
        val viewModel = viewModel("late")
        viewModel.togglePaid()

        viewModel.confirmOverduePayment(OverduePayment.TODAY)

        assertEquals(TEST_TODAY, transactions.get("late")?.date)
        assertEquals(listOf(TransactionMessage.MarkedPaidToday), messenger.shown.map { it.message })
        messenger.shown.single().undo?.invoke()
        assertEquals(LocalDate(2026, 6, 1), transactions.get("late")?.date)
        assertFalse(transactions.get("late")!!.settled)
    }

    @Test
    fun `GIVEN the date was asked WHEN the entry stops being overdue or goes away THEN the question closes`() =
        runTest {
            givenLate()
            val viewModel = viewModel("late")
            viewModel.togglePaid()
            val late = transactions.get("late")!!

            transactions.upsert(late.copy(date = TEST_TODAY))
            assertNull(viewModel.uiState.value.overduePayment)

            transactions.upsert(late)
            viewModel.togglePaid()
            assertEquals("late", viewModel.uiState.value.overduePayment?.id)
            transactions.delete("late", TEST_NOW)
            assertNull(viewModel.uiState.value.overduePayment)
        }

    @Test
    fun `GIVEN a yearly entry WHEN stopping THEN the next years go and undo restores them`() = runTest {
        seriesRepository.apply(
            SeriesWrite(
                series = TransactionSeries(
                    id = "y", kind = SeriesKind.YEARLY, accountId = "a", categoryId = "food", amountCents = -1_000L,
                    startDate = TEST_TODAY, createdAt = TEST_NOW, updatedAt = TEST_NOW,
                ),
                upserts = listOf(
                    testTransaction("y1", seriesId = "y", settled = false),
                    testTransaction("y2", seriesId = "y", settled = false).copy(
                        occurrenceMonth = TEST_TODAY.plus(1, DateTimeUnit.YEAR).yearMonth,
                        date = TEST_TODAY.plus(1, DateTimeUnit.YEAR),
                    ),
                ),
                at = TEST_NOW,
            ),
        )
        val viewModel = viewModel("y1")

        viewModel.stopRepeating()
        assertEquals(SeriesAction.Stop, viewModel.uiState.value.sheet)
        viewModel.selectScope(SeriesScope.THIS_AND_NEXT)

        assertNotNull(transactions.get("y1"))
        assertNull(transactions.get("y2"))
        assertEquals(TransactionMessage.SeriesStopped, messenger.shown.single().message)
        messenger.shown.single().undo?.invoke()
        assertNotNull(transactions.get("y2"))
    }

    @Test
    fun `GIVEN an open entry WHEN showing another one THEN the screen changes to it`() = runTest {
        val viewModel = viewModel("simple")

        viewModel.show("series", docked = false)

        assertEquals(DetailStatus.Ready, viewModel.uiState.value.status)
        assertFalse(viewModel.uiState.value.entry?.simple == true)
        viewModel.togglePaid()
        assertFalse(transactions.get("series")!!.settled)
        assertFalse(transactions.get("simple")!!.settled)
    }

    @Test
    fun `GIVEN an open sheet WHEN showing the same entry THEN nothing starts over`() = runTest {
        val viewModel = viewModel("m1")
        viewModel.delete()
        val before = viewModel.uiState.value
        assertEquals(SeriesAction.Delete, before.sheet)

        viewModel.show("m1", docked = false)

        assertEquals(before, viewModel.uiState.value)
    }

    @Test
    fun `GIVEN a finished entry brought back WHEN showing it again THEN it opens from the start`() = runTest {
        val viewModel = viewModel("simple")
        viewModel.delete()
        messenger.shown.single().undo?.invoke()

        viewModel.show("simple", docked = false)

        val state = viewModel.uiState.value
        assertEquals(DetailStatus.Ready, state.status)
        assertFalse(state.finished)
        assertFalse(state.closed)
    }

    @Test
    fun `GIVEN a delete still running WHEN another entry is shown THEN its end does not reach the new one`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val slow = object : FinancialTransactionRepository by transactions {
            override suspend fun delete(id: String, deletedAt: Instant) {
                gate.await()
                transactions.delete(id, deletedAt)
            }
        }
        val viewModel = viewModel("simple", slow)
        viewModel.delete()
        assertTrue(viewModel.uiState.value.busy)

        viewModel.show("series", docked = false)
        assertFalse(viewModel.uiState.value.busy)
        gate.complete(Unit)

        assertNull(transactions.get("simple"))
        assertFalse(viewModel.uiState.value.closed)
        assertFalse(viewModel.uiState.value.finished)
        assertEquals(DetailStatus.Ready, viewModel.uiState.value.status)
    }

    @Test
    fun `GIVEN a docked detail WHEN toggling paid twice THEN it stays open and follows the entry`() = runTest {
        val viewModel = viewModel("simple")
        viewModel.show("simple", docked = true)

        viewModel.togglePaid()
        assertTrue(transactions.get("simple")!!.settled)
        viewModel.togglePaid()

        val state = viewModel.uiState.value
        assertFalse(transactions.get("simple")!!.settled)
        assertEquals(LedgerEntryStatus.Pending, state.entry?.status)
        assertFalse(state.closed)
        assertFalse(state.locked)
    }

    @Test
    fun `GIVEN a docked detail WHEN deleting THEN it closes`() = runTest {
        val viewModel = viewModel("simple")
        viewModel.show("simple", docked = true)

        viewModel.delete()

        assertTrue(viewModel.uiState.value.closed)
    }

    @Test
    fun `GIVEN the same entry WHEN it stops being docked THEN paying closes it`() = runTest {
        val viewModel = viewModel("simple")
        viewModel.show("simple", docked = true)
        viewModel.show("simple", docked = false)

        viewModel.togglePaid()

        assertTrue(viewModel.uiState.value.closed)
    }

    @Test
    fun `GIVEN an open sheet or confirmation WHEN the entry goes away THEN both close`() = runTest {
        val choosing = viewModel("m1")
        choosing.delete()
        val deleting = viewModel("m1")
        deleting.delete()
        deleting.selectScope(SeriesScope.WHOLE_SERIES)
        assertEquals(SeriesAction.Delete, choosing.uiState.value.sheet)
        assertTrue(deleting.uiState.value.confirmDeleteAll)

        transactions.delete("m1", TEST_NOW)

        assertEquals(DetailStatus.NotFound, choosing.uiState.value.status)
        assertNull(choosing.uiState.value.sheet)
        assertFalse(deleting.uiState.value.confirmDeleteAll)
    }

    @Test
    fun `GIVEN the stop sheet WHEN choosing the whole series THEN nothing happens`() = runTest {
        val viewModel = viewModel("m1")
        viewModel.stopRepeating()

        viewModel.selectScope(SeriesScope.WHOLE_SERIES)

        assertEquals(SeriesAction.Stop, viewModel.uiState.value.sheet)
        assertFalse(viewModel.uiState.value.confirmDeleteAll)
        assertTrue(messenger.shown.isEmpty())
    }

    @Test
    fun `GIVEN a docked detail WHEN stopping the repetition THEN it stays open`() = runTest {
        val viewModel = viewModel("m1")
        viewModel.show("m1", docked = true)

        viewModel.stopRepeating()
        viewModel.selectScope(SeriesScope.THIS_AND_NEXT)

        assertEquals(TransactionMessage.SeriesStopped, messenger.shown.single().message)
        assertFalse(viewModel.uiState.value.closed)
        assertFalse(viewModel.uiState.value.locked)
    }

    @Test
    fun `GIVEN a tagged entry WHEN opened THEN only the visible tags show and a tap opens the report`() = runTest {
        tags.upsert(Tag("t1", "Viagem", TEST_NOW, TEST_NOW))
        tags.upsert(Tag("t2", "Obra", TEST_NOW, TEST_NOW))
        tags.delete("t2", TEST_NOW)
        transactions.upsert(testTransaction("tagged").copy(tagIds = listOf("t1", "t2", "gone")))
        val viewModel = viewModel("tagged")
        val events = mutableListOf<TransactionDetailUiEvent>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { viewModel.uiEvent.toList(events) }

        assertEquals(listOf("Viagem"), viewModel.uiState.value.tags.map { it.name })

        viewModel.openTag("t1")

        val navigation = events.single() as TransactionDetailUiEvent.NavigateTo
        assertEquals(TagReportNavKey("t1"), navigation.navigationModel.navKey)
    }
}
