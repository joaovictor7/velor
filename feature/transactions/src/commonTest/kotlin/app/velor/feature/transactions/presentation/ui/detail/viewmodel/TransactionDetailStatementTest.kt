package app.velor.feature.transactions.presentation.ui.detail.viewmodel

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.designsystem.component.ledger.LedgerEntryStatus
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.SeriesDraft
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.repository.FinancialTransactionRepository
import app.velor.core.domain.finance.usecase.CreateSeriesUseCase
import app.velor.core.domain.finance.usecase.DeleteSeriesOccurrenceUseCase
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.ObserveTagsUseCase
import app.velor.core.domain.finance.usecase.ReturnToStatementUseCase
import app.velor.core.domain.finance.usecase.SetTransactionSettledUseCase
import app.velor.core.domain.finance.usecase.StopSeriesRepeatingUseCase
import app.velor.core.domain.finance.usecase.UndoSaveTransactionUseCase
import app.velor.core.domain.finance.usecase.UndoSeriesChangeUseCase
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
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate

class TransactionDetailStatementTest : BaseTest() {

    private val accounts = FakeFinancialAccountRepository(
        listOf(
            testAccount("a").copy(settleInstallmentsFrom = LocalDate(2026, 1, 1), statementClosingDay = 20),
            testAccount("plain"),
        ),
    )
    private val categories = FakeCategoryRepository(listOf(testCategory("food")))
    private val transactions = FakeFinancialTransactionRepository()
    private val seriesRepository = FakeTransactionSeriesRepository(transactions = transactions)
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val messenger = RecordingMessenger<TransactionMessage>()
    private val dispatcher = UnconfinedTestDispatcher()
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val ids = SequentialIdGenerator()
    private val create = CreateSeriesUseCase(
        seriesRepository, accounts, categories, clock, ids, tags = FakeTagRepository(),
    )

    private suspend fun purchase(
        id: String = "s1",
        accountId: String = "a",
        kind: SeriesKind = SeriesKind.INSTALLMENT,
        date: LocalDate = LocalDate(2026, 8, 10),
        nextStatement: Boolean = false,
        automatic: Boolean = true,
    ) {
        create(
            SeriesDraft(
                id = id,
                kind = kind,
                type = TransactionType.EXPENSE,
                amountMagnitudeCents = 30_000L,
                installments = if (kind == SeriesKind.INSTALLMENT) 3 else null,
                date = date,
                firstSettled = false,
                autoSettle = automatic,
                afterStatementClosing = nextStatement,
                accountId = accountId,
                categoryId = "food",
            ),
        )
    }

    private fun installmentId(number: Int, seriesId: String = "s1") =
        transactions.stored.first { it.seriesId == seriesId && it.installmentNumber == number }.id

    private suspend fun takeOffStatement(id: String) {
        transactions.upsert(transactions.get(id)!!.copy(autoSettle = false))
    }

    private fun viewModel(
        id: String,
        settledTransactions: FinancialTransactionRepository = transactions,
    ) = TransactionDetailViewModel(
        transactionId = id,
        analyticSender = analyticSender,
        observeLedger = ObserveLedgerUseCase(FakeLedgerReadingRepository(accounts, transactions), clock, dispatcher),
        categories = categories,
        series = seriesRepository,
        institutions = FakeInstitutionRepository(),
        observeTags = ObserveTagsUseCase(FakeTagRepository()),
        transactions = transactions,
        setSettled = SetTransactionSettledUseCase(settledTransactions, accounts, seriesRepository, clock),
        putBackOnStatement = ReturnToStatementUseCase(settledTransactions, accounts, seriesRepository, clock),
        undoSave = UndoSaveTransactionUseCase(transactions, clock),
        deleteSeries = DeleteSeriesOccurrenceUseCase(seriesRepository, transactions, accounts, clock),
        stopSeries = StopSeriesRepeatingUseCase(seriesRepository, transactions, accounts, clock),
        undoSeries = UndoSeriesChangeUseCase(seriesRepository, clock),
        messenger = messenger,
        clock = clock,
        ids = ids,
        computation = dispatcher,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, TransactionDetailScreenAnalytic),
    )

    @Test
    fun `GIVEN an installment on the next statement WHEN its month is the current one THEN it is on the statement`() =
        runTest {
            clock.today = LocalDate(2026, 6, 20)
            purchase(date = LocalDate(2026, 5, 20), nextStatement = true)
            purchase(id = "plain", accountId = "plain", date = LocalDate(2026, 5, 20))
            val marked = installmentId(1)
            val unmarked = installmentId(1, "plain")

            assertEquals(LedgerEntryStatus.OnInvoice, viewModel(marked).uiState.value.entry!!.status)
            assertEquals(LedgerEntryStatus.Overdue, viewModel(unmarked).uiState.value.entry!!.status)
        }

    @Test
    fun `GIVEN a marked installment off the statement past its month WHEN opening THEN the detail shows it overdue`() =
        runTest {
            purchase(date = LocalDate(2026, 6, 10), nextStatement = true)
            clock.today = LocalDate(2026, 8, 5)
            takeOffStatement(installmentId(1))

            val entry = viewModel(installmentId(1)).uiState.value.entry!!

            assertEquals(LedgerEntryStatus.Overdue, entry.status)
            assertNull(entry.statementMonth)
        }

    @Test
    fun `GIVEN a pending marked installment of today WHEN opened THEN it is on the next invoice and can be paid`() =
        runTest {
            purchase(date = TEST_TODAY, nextStatement = true)

            val state = viewModel(installmentId(1)).uiState.value

            assertEquals(LedgerEntryStatus.NextInvoice, state.entry!!.status)
            assertEquals(7, state.entry.statementMonth)
            assertTrue(state.entry.canPay)
        }

    @Test
    fun `GIVEN a marked installment in its statement month WHEN taken off THEN it can be paid from the detail`() =
        runTest {
            clock.today = LocalDate(2026, 6, 20)
            purchase(date = LocalDate(2026, 5, 20), nextStatement = true)
            val id = installmentId(1)
            val first = viewModel(id)
            assertEquals(LedgerEntryStatus.OnInvoice, first.uiState.value.entry!!.status)
            assertFalse(first.uiState.value.entry!!.canPay)

            first.togglePaid()

            assertEquals(TransactionMessage.TakenOffStatement, messenger.shown.single().message)
            assertFalse(transactions.get(id)!!.autoSettle)
            val entry = viewModel(id).uiState.value.entry!!
            assertEquals(LedgerEntryStatus.Pending, entry.status)
            assertTrue(entry.canPay)
        }

    @Test
    fun `GIVEN a pending marked installment WHEN paying ahead THEN it is paid on its date and counts later`() =
        runTest {
            purchase(date = TEST_TODAY, nextStatement = true)
            val viewModel = viewModel(installmentId(1))

            viewModel.togglePaid()

            assertEquals(TransactionMessage.MarkedPaid, messenger.shown.single().message)
            assertEquals(TEST_TODAY, transactions.get(installmentId(1))!!.date)
            assertTrue(transactions.get(installmentId(1))!!.settled)
            assertEquals(LedgerEntryStatus.NextInvoicePaid, viewModel.uiState.value.entry!!.status)
        }

    @Test
    fun `GIVEN a paid marked installment WHEN toggling THEN it goes back to the next invoice as pending`() =
        runTest {
            purchase(date = TEST_TODAY, nextStatement = true)
            viewModel(installmentId(1)).togglePaid()
            messenger.shown.clear()
            val viewModel = viewModel(installmentId(1))
            assertEquals(LedgerEntryStatus.NextInvoicePaid, viewModel.uiState.value.entry!!.status)

            viewModel.togglePaid()

            assertEquals(TransactionMessage.MarkedPending, messenger.shown.single().message)
            assertFalse(transactions.get(installmentId(1))!!.settled)
            assertEquals(LedgerEntryStatus.NextInvoice, viewModel.uiState.value.entry!!.status)
        }

    @Test
    fun `GIVEN a marked installment dated in the future WHEN paid ahead THEN it is paid on its date and keeps the mark`() =
        runTest {
            purchase(date = TEST_TODAY, nextStatement = true)
            val viewModel = viewModel(installmentId(2))

            assertEquals(LedgerEntryStatus.NextInvoice, viewModel.uiState.value.entry!!.status)
            assertTrue(viewModel.uiState.value.outcome!!.canPay)
            viewModel.togglePaid()

            assertEquals(TransactionMessage.MarkedPaid, messenger.shown.single().message)
            val stored = transactions.get(installmentId(2))!!
            assertTrue(stored.settled)
            assertEquals(LocalDate(2026, 7, 15), stored.date)
            assertTrue(stored.onNextStatement)
        }

    @Test
    fun `GIVEN an unmarked installment dated in the future WHEN paid and undone THEN it is paid on its date and then pending`() =
        runTest {
            purchase(accountId = "plain", date = LocalDate(2026, 8, 10))
            val id = installmentId(1)
            val first = viewModel(id)
            assertEquals(LedgerEntryStatus.Pending, first.uiState.value.entry!!.status)
            assertTrue(first.uiState.value.entry!!.canPay)

            first.togglePaid()

            assertEquals(TransactionMessage.MarkedPaid, messenger.shown.single().message)
            assertTrue(transactions.get(id)!!.settled)
            assertEquals(LocalDate(2026, 8, 10), transactions.get(id)?.date)
            messenger.shown.clear()
            val second = viewModel(id)
            assertEquals(LedgerEntryStatus.Settled, second.uiState.value.entry!!.status)
            second.togglePaid()
            assertEquals(TransactionMessage.MarkedPending, messenger.shown.single().message)
            assertFalse(transactions.get(id)!!.settled)
        }

    @Test
    fun `GIVEN a monthly occurrence dated in the future WHEN paid THEN it moves to today`() =
        runTest {
            purchase(id = "m1", accountId = "plain", kind = SeriesKind.MONTHLY, date = LocalDate(2026, 8, 10))
            val id = transactions.stored.first { it.seriesId == "m1" }.id
            val viewModel = viewModel(id)

            assertTrue(viewModel.uiState.value.outcome!!.canPay)
            viewModel.togglePaid()

            assertEquals(TransactionMessage.MarkedPaidToday, messenger.shown.single().message)
            assertEquals(TEST_TODAY, transactions.get(id)?.date)
            assertTrue(transactions.get(id)!!.settled)
        }

    @Test
    fun `GIVEN a marked installment in its statement month WHEN opened THEN it has no statement month of its own`() =
        runTest {
            clock.today = LocalDate(2026, 6, 20)
            purchase(date = LocalDate(2026, 5, 20), nextStatement = true)

            val entry = viewModel(installmentId(1)).uiState.value.entry!!

            assertEquals(LedgerEntryStatus.OnInvoice, entry.status)
            assertNull(entry.statementMonth)
        }

    @Test
    fun `GIVEN a purchase paid by hand WHEN opened THEN it says so`() =
        runTest {
            purchase(date = LocalDate(2026, 5, 10), automatic = false)

            val state = viewModel(installmentId(2)).uiState.value

            assertTrue(state.paidByHand)
            assertEquals(LedgerEntryStatus.Overdue, viewModel(installmentId(1)).uiState.value.entry!!.status)
        }

    @Test
    fun `GIVEN every installment taken off one by one WHEN opened THEN the purchase is not paid by hand`() = runTest {
        purchase()
        listOf(1, 2, 3).forEach { takeOffStatement(installmentId(it)) }

        val state = viewModel(installmentId(2)).uiState.value

        assertFalse(state.paidByHand)
    }

    @Test
    fun `GIVEN an installment before the closing WHEN opened THEN it says when the statement counts it as paid`() =
        runTest {
            purchase(date = LocalDate(2026, 6, 10))

            val state = viewModel(installmentId(1)).uiState.value

            assertEquals(LedgerEntryStatus.AwaitingStatement, state.entry!!.status)
            assertEquals(LocalDate(2026, 6, 20), state.outcome!!.awaitedStatementDate)
        }

    @Test
    fun `GIVEN an installment on the next statement WHEN opened THEN the date is the one of that statement`() =
        runTest {
            purchase(date = TEST_TODAY, nextStatement = true)

            val state = viewModel(installmentId(1)).uiState.value

            assertEquals(LocalDate(2026, 7, 20), state.outcome!!.awaitedStatementDate)
        }

    @Test
    fun `GIVEN an installment out of the calculations WHEN opened THEN it still awaits the statement`() =
        runTest {
            purchase(date = LocalDate(2026, 6, 10))
            val id = installmentId(1)
            transactions.upsert(transactions.get(id)!!.copy(excludedFromTotals = true))

            val state = viewModel(id).uiState.value

            assertEquals(LocalDate(2026, 6, 20), state.outcome!!.awaitedStatementDate)
        }

    @Test
    fun `GIVEN nothing that awaits WHEN opened THEN there is no statement date`() = runTest {
        purchase(date = LocalDate(2026, 6, 10), accountId = "plain")
        purchase(id = "paid", date = LocalDate(2026, 6, 10))
        transactions.upsert(transactions.get(installmentId(1, "paid"))!!.copy(settled = true))
        purchase(id = "closed", date = LocalDate(2026, 5, 10))

        listOf(installmentId(1), installmentId(1, "paid"), installmentId(1, "closed")).forEach {
            assertNull(viewModel(it).uiState.value.outcome!!.awaitedStatementDate)
        }
    }

    private class GatedTransactions(
        private val stored: FinancialTransactionRepository,
    ) : FinancialTransactionRepository by stored {
        var gate = CompletableDeferred<Unit>()
        var writes = 0

        override suspend fun upsert(transaction: FinancialTransaction) {
            gate.await()
            writes++
            stored.upsert(transaction)
        }
    }

    @Test
    fun `GIVEN a payment being written WHEN tapping again THEN it is written only once`() = runTest {
        purchase()
        val gated = GatedTransactions(transactions)
        val viewModel = viewModel(installmentId(1), gated)

        viewModel.togglePaid()
        viewModel.togglePaid()

        assertTrue(viewModel.uiState.value.locked)
        gated.gate.complete(Unit)

        assertEquals(1, gated.writes)
        assertEquals(1, messenger.shown.size)
    }

    @Test
    fun `GIVEN a payment that succeeded WHEN the screen is told to close THEN no other action is accepted`() = runTest {
        purchase()
        val id = installmentId(1)
        val viewModel = viewModel(id)

        viewModel.togglePaid()
        viewModel.closeHandled()
        viewModel.togglePaid()
        viewModel.delete()
        viewModel.edit()

        assertTrue(transactions.get(id)!!.settled)
        assertEquals(1, messenger.shown.size)
        assertNull(viewModel.uiState.value.sheet)
        assertTrue(viewModel.uiState.value.locked)
    }

    @Test
    fun `GIVEN a payment that fails WHEN tapping again THEN the screen is free and the payment goes through`() = runTest {
        purchase()
        val id = installmentId(1)
        val gated = GatedTransactions(transactions)
        val viewModel = viewModel(id, gated)

        viewModel.togglePaid()
        assertTrue(viewModel.uiState.value.locked)
        gated.gate.completeExceptionally(IllegalStateException("boom"))

        assertEquals(TransactionMessage.Failed, messenger.shown.single().message)
        assertFalse(viewModel.uiState.value.locked)

        gated.gate = CompletableDeferred(Unit)
        viewModel.togglePaid()

        assertTrue(transactions.get(id)!!.settled)
        assertTrue(viewModel.uiState.value.locked)
    }

    @Test
    fun `GIVEN a payment that was undone WHEN the installment is opened again THEN a new action is accepted`() = runTest {
        purchase()
        val id = installmentId(1)
        val first = viewModel(id)
        first.togglePaid()
        messenger.shown.single().undo?.invoke()

        first.togglePaid()
        assertFalse(transactions.get(id)!!.settled)

        val reopened = viewModel(id)
        reopened.togglePaid()

        assertTrue(transactions.get(id)!!.settled)
        assertEquals(2, messenger.shown.size)
        assertTrue(reopened.uiState.value.locked)
    }

    private suspend fun offStatementInstallment(today: LocalDate): String {
        clock.today = today
        purchase(date = LocalDate(2026, 6, 10))
        return installmentId(1).also { takeOffStatement(it) }
    }

    @Test
    fun `GIVEN a closed statement WHEN going back to it THEN the message says paid and the screen closes`() = runTest {
        val id = offStatementInstallment(LocalDate(2026, 6, 25))
        val viewModel = viewModel(id)
        assertTrue(viewModel.uiState.value.offStatement)

        viewModel.returnToStatement()

        assertEquals(TransactionMessage.BackOnStatementPaid, messenger.shown.single().message)
        assertTrue(transactions.get(id)!!.autoSettle)
        assertFalse(transactions.get(id)!!.settled)
        assertTrue(viewModel.uiState.value.closed)
        assertTrue(viewModel.uiState.value.finished)
    }

    @Test
    fun `GIVEN an open statement WHEN going back and undoing THEN it awaits and then leaves the statement again`() =
        runTest {
            val id = offStatementInstallment(LocalDate(2026, 6, 15))

            viewModel(id).returnToStatement()

            assertEquals(TransactionMessage.BackOnStatementAwaiting, messenger.shown.single().message)
            messenger.shown.single().undo!!.invoke()

            assertFalse(transactions.get(id)!!.autoSettle)
            assertFalse(transactions.get(id)!!.settled)
            assertTrue(viewModel(id).uiState.value.offStatement)
        }

    @Test
    fun `GIVEN a docked detail WHEN going back to the statement THEN it stays open and updates the note`() = runTest {
        val id = offStatementInstallment(LocalDate(2026, 6, 15))
        val viewModel = viewModel(id)
        viewModel.show(id, docked = true)

        viewModel.returnToStatement()

        val state = viewModel.uiState.value
        assertFalse(state.closed)
        assertFalse(state.finished)
        assertFalse(state.locked)
        assertFalse(state.offStatement)
        assertEquals(LocalDate(2026, 6, 20), state.outcome!!.awaitedStatementDate)
    }

    @Test
    fun `GIVEN a return being written WHEN tapping again THEN it is written only once`() = runTest {
        val id = offStatementInstallment(LocalDate(2026, 6, 15))
        val gated = GatedTransactions(transactions)
        val viewModel = viewModel(id, gated)

        viewModel.returnToStatement()
        viewModel.returnToStatement()

        assertTrue(viewModel.uiState.value.locked)
        gated.gate.complete(Unit)

        assertEquals(1, gated.writes)
        assertEquals(1, messenger.shown.size)
    }

    @Test
    fun `GIVEN a return that fails WHEN tapping again THEN the screen is free and the return goes through`() = runTest {
        val id = offStatementInstallment(LocalDate(2026, 6, 15))
        val gated = GatedTransactions(transactions)
        val viewModel = viewModel(id, gated)

        viewModel.returnToStatement()
        gated.gate.completeExceptionally(IllegalStateException("boom"))

        assertEquals(TransactionMessage.Failed, messenger.shown.single().message)
        assertFalse(viewModel.uiState.value.locked)
        assertTrue(viewModel.uiState.value.offStatement)
        assertFalse(transactions.get(id)!!.autoSettle)

        gated.gate = CompletableDeferred(Unit)
        viewModel.returnToStatement()

        assertTrue(transactions.get(id)!!.autoSettle)
    }

    @Test
    fun `GIVEN a purchase paid by hand WHEN opening THEN going back to the statement is not offered`() = runTest {
        purchase(date = LocalDate(2026, 6, 10), automatic = false)
        val id = installmentId(1)
        takeOffStatement(id)
        val viewModel = viewModel(id)

        assertFalse(viewModel.uiState.value.offStatement)
        viewModel.returnToStatement()

        assertTrue(messenger.shown.isEmpty())
        assertFalse(transactions.get(id)!!.autoSettle)
    }
}
