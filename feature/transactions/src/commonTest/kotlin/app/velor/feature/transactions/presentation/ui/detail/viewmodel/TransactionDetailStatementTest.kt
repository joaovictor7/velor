package app.velor.feature.transactions.presentation.ui.detail.viewmodel

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.designsystem.component.ledger.LedgerEntryStatus
import app.velor.core.domain.finance.model.SeriesDraft
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.TransactionSeriesRepository
import app.velor.core.domain.finance.rule.SeriesWrite
import app.velor.core.domain.finance.rule.StatementDirection
import app.velor.core.domain.finance.usecase.CreateSeriesUseCase
import app.velor.core.domain.finance.usecase.DeleteSeriesOccurrenceUseCase
import app.velor.core.domain.finance.usecase.MoveInstallmentStatementUseCase
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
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
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TransactionDetailStatementTest : BaseTest() {

    private val accounts = FakeFinancialAccountRepository(
        listOf(
            testAccount("a").copy(settleInstallmentsFrom = LocalDate(2026, 1, 1), statementClosingDay = 20),
            testAccount("late").copy(settleInstallmentsFrom = LocalDate(2026, 8, 1), statementClosingDay = 20),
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
    private val create = CreateSeriesUseCase(seriesRepository, accounts, categories, clock, ids)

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

    private fun dates(seriesId: String = "s1") =
        transactions.stored.filter { it.seriesId == seriesId }.sortedBy { it.installmentNumber }.map { it.date }

    private fun marks(seriesId: String = "s1") =
        transactions.stored.filter { it.seriesId == seriesId }.sortedBy { it.installmentNumber }.map { it.onNextStatement }

    private fun viewModel(
        id: String,
        moveAccounts: FinancialAccountRepository = accounts,
        moveSeries: TransactionSeriesRepository = seriesRepository,
    ) = TransactionDetailViewModel(
        transactionId = id,
        analyticSender = analyticSender,
        observeLedger = ObserveLedgerUseCase(FakeLedgerReadingRepository(accounts, transactions), clock, dispatcher),
        categories = categories,
        series = seriesRepository,
        institutions = FakeInstitutionRepository(),
        transactions = transactions,
        setSettled = SetTransactionSettledUseCase(transactions, accounts, seriesRepository, clock),
        undoSave = UndoSaveTransactionUseCase(transactions, clock),
        deleteSeries = DeleteSeriesOccurrenceUseCase(seriesRepository, transactions, accounts, clock),
        stopSeries = StopSeriesRepeatingUseCase(seriesRepository, transactions, accounts, clock),
        undoSeries = UndoSeriesChangeUseCase(seriesRepository, clock),
        moveInstallment = MoveInstallmentStatementUseCase(moveSeries, transactions, moveAccounts, clock),
        messenger = messenger,
        clock = clock,
        ids = ids,
        statementMonthName = { month, withYear -> if (withYear) "$month+year" else month.toString() },
        computation = dispatcher,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, TransactionDetailScreenAnalytic),
    )

    @Test
    fun `GIVEN an installment of an account with a statement WHEN opening THEN the invoice row shows its month`() =
        runTest {
            purchase()

            val invoice = viewModel(installmentId(2)).uiState.value.invoice

            assertNotNull(invoice)
            assertEquals(YearMonth(2026, 9), invoice.month)
            assertFalse(invoice.lastInstallment)
        }

    @Test
    fun `GIVEN the last installment WHEN opening THEN the row knows it is the last one`() = runTest {
        purchase()

        assertTrue(viewModel(installmentId(3)).uiState.value.invoice!!.lastInstallment)
    }

    @Test
    fun `GIVEN entries that are not installments of an account with a statement WHEN opening THEN there is no row`() =
        runTest {
            purchase(id = "plain", accountId = "plain")
            purchase(id = "monthly", kind = SeriesKind.MONTHLY, date = TEST_TODAY)
            transactions.upsert(testTransaction("simple", accountId = "a"))

            assertNull(viewModel(installmentId(1, "plain")).uiState.value.invoice)
            assertNull(viewModel(transactions.stored.first { it.seriesId == "monthly" }.id).uiState.value.invoice)
            assertNull(viewModel("simple").uiState.value.invoice)
        }

    @Test
    fun `GIVEN installments that count in their own month WHEN opening THEN the back arrows are off and the next are on`() =
        runTest {
            purchase()

            val second = viewModel(installmentId(2)).uiState.value.invoice!!
            val first = viewModel(installmentId(1)).uiState.value.invoice!!

            assertFalse(second.canGoBack)
            assertTrue(second.canGoForward)
            assertFalse(first.canGoBack)
            assertTrue(first.canGoForward)
        }

    @Test
    fun `GIVEN an installment on the next statement WHEN opening THEN the row names the month it counts in`() =
        runTest {
            purchase(nextStatement = true)

            val invoice = viewModel(installmentId(1)).uiState.value.invoice!!

            assertEquals(YearMonth(2026, 9), invoice.month)
            assertTrue(invoice.followsStatement)
            assertTrue(invoice.canGoBack)
            assertFalse(invoice.canGoForward)
        }

    @Test
    fun `GIVEN an installment on the next statement WHEN its month is the current one THEN it is on the statement`() =
        runTest {
            purchase(date = LocalDate(2026, 5, 20), nextStatement = true)
            purchase(id = "plain", accountId = "plain", date = LocalDate(2026, 5, 20))
            val marked = installmentId(1)
            val unmarked = installmentId(1, "plain")

            assertEquals(LedgerEntryStatus.OnInvoice, viewModel(marked).uiState.value.entry!!.status)
            assertEquals(LedgerEntryStatus.Overdue, viewModel(unmarked).uiState.value.entry!!.status)
        }

    @Test
    fun `GIVEN an installment WHEN moving to the next statement THEN it and the next ones keep their dates and it can be undone`() =
        runTest {
            purchase()
            val viewModel = viewModel(installmentId(2))

            viewModel.moveStatement(StatementDirection.NEXT)

            assertEquals(
                listOf(LocalDate(2026, 8, 10), LocalDate(2026, 9, 10), LocalDate(2026, 10, 10)),
                dates(),
            )
            assertEquals(listOf(false, true, true), marks())
            assertEquals(TransactionMessage.StatementMoved("2026-10"), messenger.shown.single().message)
            assertTrue(viewModel.uiState.value.closed)
            assertFalse(viewModel.uiState.value.busy)

            messenger.shown.single().undo?.invoke()

            assertEquals(
                listOf(LocalDate(2026, 8, 10), LocalDate(2026, 9, 10), LocalDate(2026, 10, 10)),
                dates(),
            )
            assertEquals(listOf(false, false, false), marks())
        }

    @Test
    fun `GIVEN the first installment on the next statement WHEN moving back THEN all of them return to their own month`() = runTest {
        purchase(nextStatement = true)
        val viewModel = viewModel(installmentId(1))

        viewModel.moveStatement(StatementDirection.PREVIOUS)

        assertEquals(
            listOf(LocalDate(2026, 8, 10), LocalDate(2026, 9, 10), LocalDate(2026, 10, 10)),
            dates(),
        )
        assertEquals(listOf(false, false, false), marks())
        assertEquals(TransactionMessage.StatementMoved("2026-08"), messenger.shown.single().message)
    }

    @Test
    fun `GIVEN a back arrow that is off WHEN moving back THEN nothing happens`() = runTest {
        purchase()
        val before = dates()
        val viewModel = viewModel(installmentId(2))

        viewModel.moveStatement(StatementDirection.PREVIOUS)

        assertEquals(before, dates())
        assertEquals(listOf(false, false, false), marks())
        assertTrue(messenger.shown.isEmpty())
        assertFalse(viewModel.uiState.value.closed)
    }

    @Test
    fun `GIVEN a move in progress WHEN tapping again THEN only one move is written`() = runTest {
        purchase()
        val writes = seriesRepository.applied.size
        val gate = CompletableDeferred<Unit>()
        val gated = object : TransactionSeriesRepository by seriesRepository {
            override suspend fun apply(write: SeriesWrite) {
                gate.await()
                seriesRepository.apply(write)
            }
        }
        val viewModel = viewModel(installmentId(1), moveSeries = gated)

        viewModel.moveStatement(StatementDirection.NEXT)
        viewModel.moveStatement(StatementDirection.NEXT)

        assertTrue(viewModel.uiState.value.busy)
        gate.complete(Unit)

        assertEquals(writes + 1, seriesRepository.applied.size)
        assertEquals(1, messenger.shown.size)
        assertEquals(LocalDate(2026, 8, 10), dates().first())
        assertEquals(listOf(true, true, true), marks())
        assertFalse(viewModel.uiState.value.busy)
    }

    @Test
    fun `GIVEN a write that fails WHEN moving THEN the generic error shows and the row is usable again`() = runTest {
        purchase()
        val viewModel = viewModel(installmentId(1))
        seriesRepository.failure = IllegalStateException("boom")

        viewModel.moveStatement(StatementDirection.NEXT)

        assertEquals(TransactionMessage.Failed, messenger.shown.single().message)
        assertFalse(viewModel.uiState.value.busy)
        assertFalse(viewModel.uiState.value.closed)
    }

    @Test
    fun `GIVEN an unreadable installment in the series WHEN moving THEN it warns and nothing moves`() = runTest {
        purchase()
        val before = dates()
        transactions.unreadableSeriesIds += "s1"
        val viewModel = viewModel(installmentId(2))

        viewModel.moveStatement(StatementDirection.NEXT)

        assertEquals(TransactionMessage.UnreadableRecords, messenger.shown.single().message)
        assertEquals(before, dates())
        assertFalse(viewModel.uiState.value.busy)
        assertFalse(viewModel.uiState.value.closed)
    }

    @Test
    fun `GIVEN a statement that no longer accepts the move WHEN moving forward THEN the blocked message shows`() =
        runTest {
            purchase()
            val stale = FakeFinancialAccountRepository(
                listOf(testAccount("a").copy(settleInstallmentsFrom = LocalDate(2026, 10, 1), statementClosingDay = 20)),
            )
            val viewModel = viewModel(installmentId(1), moveAccounts = stale)

            viewModel.moveStatement(StatementDirection.NEXT)

            assertEquals(TransactionMessage.StatementMoveBlocked, messenger.shown.single().message)
            assertEquals(listOf(false, false, false), marks())
        }

    @Test
    fun `GIVEN an account that lost its statement WHEN moving THEN the no statement message shows`() = runTest {
        purchase()
        val stale = FakeFinancialAccountRepository(listOf(testAccount("a")))
        val viewModel = viewModel(installmentId(1), moveAccounts = stale)

        viewModel.moveStatement(StatementDirection.NEXT)

        assertEquals(TransactionMessage.StatementOff, messenger.shown.single().message)
    }

    @Test
    fun `GIVEN a marked installment of an account without a statement WHEN opening THEN the back arrow is on and the title names the month`() =
        runTest {
            purchase(nextStatement = true)
            accounts.upsert(testAccount("a"))

            val invoice = viewModel(installmentId(1)).uiState.value.invoice!!

            assertEquals(YearMonth(2026, 9), invoice.month)
            assertTrue(invoice.followsStatement)
            assertTrue(invoice.canGoBack)
            assertFalse(invoice.canGoForward)
        }

    @Test
    fun `GIVEN a plain installment of an account without a statement WHEN opening THEN there is no row`() = runTest {
        purchase()
        accounts.upsert(testAccount("a"))

        assertEquals(null, viewModel(installmentId(1)).uiState.value.invoice)
    }

    @Test
    fun `GIVEN an installment before the statement starts WHEN opened THEN it is off the statement with the arrows by the move rules`() =
        runTest {
            purchase(accountId = "late", date = LocalDate(2026, 7, 10))

            val before = viewModel(installmentId(1)).uiState.value.invoice!!

            assertFalse(before.followsStatement)
            assertFalse(before.canGoBack)
            assertTrue(before.canGoForward)
        }

    @Test
    fun `GIVEN an installment in the month the statement starts WHEN opened THEN the row names its statement`() =
        runTest {
            purchase(accountId = "late", date = LocalDate(2026, 7, 10))

            val first = viewModel(installmentId(2)).uiState.value.invoice!!

            assertTrue(first.followsStatement)
            assertEquals(YearMonth(2026, 8), first.month)
        }

    @Test
    fun `GIVEN an installment taken off the statement WHEN opened THEN it is off the statement`() = runTest {
        purchase()
        takeOffStatement(installmentId(2))

        val invoice = viewModel(installmentId(2)).uiState.value.invoice!!

        assertFalse(invoice.followsStatement)
        assertTrue(invoice.canGoForward)
    }

    @Test
    fun `GIVEN an installment off the statement WHEN moved to the next statement THEN it is marked and the message says statement`() =
        runTest {
            purchase()
            takeOffStatement(installmentId(2))

            viewModel(installmentId(2)).moveStatement(StatementDirection.NEXT)

            assertTrue(transactions.stored.first { it.id == installmentId(2) }.onNextStatement)
            assertEquals(TransactionMessage.StatementMoved("2026-10"), messenger.shown.single().message)
        }

    @Test
    fun `GIVEN an installment before the statement starts WHEN the next statement is still without one THEN the arrow is off and nothing happens`() =
        runTest {
            purchase(accountId = "late", date = LocalDate(2026, 5, 10))
            val viewModel = viewModel(installmentId(1))

            assertFalse(viewModel.uiState.value.invoice!!.canGoForward)
            viewModel.moveStatement(StatementDirection.NEXT)

            assertTrue(messenger.shown.isEmpty())
            assertEquals(listOf(false, false, false), marks())
        }

    @Test
    fun `GIVEN an installment before the statement starts WHEN moved into the month it starts THEN the message names the statement`() =
        runTest {
            purchase(accountId = "late", date = LocalDate(2026, 5, 10))

            viewModel(installmentId(3)).moveStatement(StatementDirection.NEXT)

            assertEquals(TransactionMessage.StatementMoved("2026-08"), messenger.shown.single().message)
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
    fun `GIVEN a marked installment of an account without a statement WHEN moving back THEN the off statement message shows`() =
        runTest {
            purchase(nextStatement = true)
            accounts.upsert(testAccount("a"))

            viewModel(installmentId(1)).moveStatement(StatementDirection.PREVIOUS)

            assertEquals(listOf(false, false, false), marks())
            assertEquals(TransactionMessage.TakenOffStatement, messenger.shown.single().message)
        }

    @Test
    fun `GIVEN a purchase across the year WHEN opened and moved THEN the year shows only outside the current one`() =
        runTest {
            purchase(date = LocalDate(2026, 12, 10))

            val december = viewModel(installmentId(1))
            val january = viewModel(installmentId(2)).uiState.value.invoice!!
            assertFalse(december.uiState.value.invoice!!.showYear)
            assertTrue(january.showYear)

            december.moveStatement(StatementDirection.NEXT)

            assertEquals(TransactionMessage.StatementMoved("2027-01+year"), messenger.shown.single().message)
        }

    @Test
    fun `GIVEN a move that succeeded WHEN tapping again after the screen is told to close THEN nothing else is accepted`() =
        runTest {
            purchase()
            val viewModel = viewModel(installmentId(1))

            viewModel.moveStatement(StatementDirection.NEXT)
            viewModel.closeHandled()
            viewModel.moveStatement(StatementDirection.NEXT)
            viewModel.moveStatement(StatementDirection.PREVIOUS)
            viewModel.delete()
            viewModel.edit()
            viewModel.togglePaid()

            assertEquals(LocalDate(2026, 8, 10), dates().first())
            assertEquals(listOf(true, true, true), marks())
            assertEquals(1, messenger.shown.size)
            assertNull(viewModel.uiState.value.sheet)
            assertTrue(viewModel.uiState.value.locked)
        }

    @Test
    fun `GIVEN a move that was undone WHEN the installment is opened again THEN a new move is accepted`() = runTest {
        purchase()
        viewModel(installmentId(1)).moveStatement(StatementDirection.NEXT)
        messenger.shown.single().undo?.invoke()

        val reopened = viewModel(installmentId(1))
        reopened.moveStatement(StatementDirection.NEXT)

        assertTrue(reopened.uiState.value.finished)
        assertEquals(2, messenger.shown.size)
        assertEquals(listOf(true, true, true), marks())
    }

    @Test
    fun `GIVEN a move that failed WHEN tapping again THEN the screen is free and the move goes through`() = runTest {
        purchase()
        val viewModel = viewModel(installmentId(1))
        seriesRepository.failure = IllegalStateException("boom")
        viewModel.moveStatement(StatementDirection.NEXT)
        assertFalse(viewModel.uiState.value.locked)

        seriesRepository.failure = null
        viewModel.moveStatement(StatementDirection.NEXT)

        assertEquals(listOf(true, true, true), marks())
        assertTrue(viewModel.uiState.value.finished)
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
            purchase(date = LocalDate(2026, 5, 20), nextStatement = true)

            val entry = viewModel(installmentId(1)).uiState.value.entry!!

            assertEquals(LedgerEntryStatus.OnInvoice, entry.status)
            assertNull(entry.statementMonth)
        }

    @Test
    fun `GIVEN a purchase paid by hand WHEN opened THEN it says so and keeps the statement row and the arrows`() =
        runTest {
            purchase(date = LocalDate(2026, 5, 10), automatic = false)

            val state = viewModel(installmentId(2)).uiState.value

            assertTrue(state.paidByHand)
            assertTrue(state.invoice!!.followsStatement)
            assertTrue(state.invoice!!.canGoForward)
            assertEquals(LedgerEntryStatus.Overdue, viewModel(installmentId(1)).uiState.value.entry!!.status)
        }

    @Test
    fun `GIVEN every installment taken off one by one WHEN opened THEN the purchase is not paid by hand`() = runTest {
        purchase()
        listOf(1, 2, 3).forEach { takeOffStatement(installmentId(it)) }

        val state = viewModel(installmentId(2)).uiState.value

        assertFalse(state.paidByHand)
        assertFalse(state.invoice!!.followsStatement)
    }
}
