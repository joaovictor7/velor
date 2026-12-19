package app.velor.feature.transactions.presentation.ui.detail.viewmodel

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.SetTransactionSettledUseCase
import app.velor.core.domain.finance.usecase.UndoSaveTransactionUseCase
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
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
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import app.velor.core.designsystem.component.ledger.LedgerEntryStatus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TransactionDetailViewModelTest : BaseTest() {

    private val accounts = FakeFinancialAccountRepository(listOf(testAccount("a")))
    private val categories = FakeCategoryRepository(listOf(testCategory("food")))
    private val transactions = FakeFinancialTransactionRepository(
        listOf(
            testTransaction("simple", settledOn = null),
            testTransaction("series", seriesId = "s"),
        ),
    )
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val messenger = RecordingMessenger<TransactionMessage>()
    private val dispatcher = UnconfinedTestDispatcher()
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)

    private fun viewModel(id: String) = TransactionDetailViewModel(
        transactionId = id,
        analyticSender = analyticSender,
        observeLedger = ObserveLedgerUseCase(accounts, transactions, clock, dispatcher),
        categories = categories,
        series = FakeTransactionSeriesRepository(),
        transactions = transactions,
        setSettled = SetTransactionSettledUseCase(transactions, accounts, clock),
        undoSave = UndoSaveTransactionUseCase(transactions, clock),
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
    fun `GIVEN a missing entry WHEN opening THEN the state is not found`() = runTest {
        assertEquals(DetailStatus.NotFound, viewModel("none").uiState.value.status)
    }

    @Test
    fun `GIVEN a pending entry WHEN toggling paid THEN it is paid and the screen closes`() = runTest {
        val viewModel = viewModel("simple")

        viewModel.togglePaid()

        assertNotNull(transactions.get("simple")?.settledOn)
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

    private suspend fun settlingInstallment(settledOn: LocalDate?) {
        accounts.upsert(testAccount("a").copy(settleInstallmentsFrom = LocalDate(2026, 6, 1)))
        transactions.upsert(testTransaction("inst", seriesId = "s", settledOn = settledOn).copy(installmentNumber = 1))
    }

    @Test
    fun `GIVEN an installment paid by hand on a settling account WHEN marking pending THEN it is really pending`() =
        runTest {
            settlingInstallment(TEST_TODAY)
            val viewModel = viewModel("inst")

            viewModel.togglePaid()

            assertEquals(TransactionMessage.MarkedPending, messenger.shown.single().message)
            assertEquals(LedgerEntryStatus.Pending, viewModel.uiState.value.entry?.status)
        }

    @Test
    fun `GIVEN an installment on the statement WHEN taking it off THEN it becomes pending with its own message`() =
        runTest {
            settlingInstallment(null)
            val viewModel = viewModel("inst")
            assertEquals(LedgerEntryStatus.OnInvoice, viewModel.uiState.value.entry?.status)

            viewModel.togglePaid()

            assertEquals(TransactionMessage.TakenOffStatement, messenger.shown.single().message)
            assertEquals(LedgerEntryStatus.Pending, viewModel.uiState.value.entry?.status)
        }
}
