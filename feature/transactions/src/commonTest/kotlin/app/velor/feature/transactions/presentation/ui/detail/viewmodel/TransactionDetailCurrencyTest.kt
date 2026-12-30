package app.velor.feature.transactions.presentation.ui.detail.viewmodel

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.TransactionType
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
import app.velor.feature.transactions.presentation.testTransaction
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest

class TransactionDetailCurrencyTest : BaseTest() {

    private val accounts = FakeFinancialAccountRepository(
        listOf(
            testAccount("brl").copy(openingBalanceCents = 20_000L),
            testAccount("brl2"),
            testAccount("usd", currency = "USD"),
        ),
    )
    private val categories = FakeCategoryRepository(listOf(testCategory("food")))
    private val transactions = FakeFinancialTransactionRepository(
        listOf(
            testTransaction(
                "cross", accountId = "brl", type = TransactionType.TRANSFER, counterAccountId = "usd",
                amountCents = -5_000L, counterAmountCents = 1_000L, categoryId = null,
            ),
            testTransaction(
                "same", accountId = "brl", type = TransactionType.TRANSFER, counterAccountId = "brl2",
                amountCents = -5_000L, categoryId = null,
            ),
            testTransaction("dollar", accountId = "usd", currency = "USD", settled = false),
            testTransaction("m1", accountId = "usd", currency = "USD", amountCents = -1_000L, seriesId = "s"),
        ),
    )
    private val seriesRepository = FakeTransactionSeriesRepository(
        initial = listOf(
            TransactionSeries(
                id = "s", kind = SeriesKind.MONTHLY, accountId = "usd", categoryId = "food", amountCents = -1_000L,
                startDate = TEST_TODAY, createdAt = TEST_NOW, updatedAt = TEST_NOW, currency = "USD",
            ),
        ),
        transactions = transactions,
    )
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val messenger = RecordingMessenger<TransactionMessage>()
    private val dispatcher = UnconfinedTestDispatcher()
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)

    private fun viewModel(id: String) = TransactionDetailViewModel(
        transactionId = id,
        analyticSender = analyticSender,
        observeLedger = ObserveLedgerUseCase(FakeLedgerReadingRepository(accounts, transactions), clock, dispatcher),
        categories = categories,
        series = seriesRepository,
        institutions = FakeInstitutionRepository(),
        observeTags = ObserveTagsUseCase(FakeTagRepository()),
        transactions = transactions,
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
    fun `GIVEN a transfer between currencies WHEN opening THEN both amounts are shown each in its currency`() =
        runTest {
            val state = viewModel("cross").uiState.value

            assertEquals(TransferAmounts(5_000L, "BRL", 1_000L, "USD"), state.transfer)
            assertEquals("BRL", state.entry?.currencyCode)
        }

    @Test
    fun `GIVEN a transfer in the same currency WHEN opening THEN there is a single amount`() = runTest {
        assertNull(viewModel("same").uiState.value.transfer)
    }

    @Test
    fun `GIVEN an entry of an account in another currency WHEN opening THEN it carries that currency`() = runTest {
        val state = viewModel("dollar").uiState.value

        assertEquals("USD", state.entry?.currencyCode)
        assertNull(state.transfer)
    }

    @Test
    fun `GIVEN a series in another currency WHEN opening THEN the impact is measured in that currency`() = runTest {
        val state = viewModel("m1").uiState.value

        assertEquals("USD", state.entry?.currencyCode)
        assertEquals(1_000L, state.impact?.balanceChangeIfDeletedCents)
    }

    @Test
    fun `GIVEN a pending entry in another currency WHEN toggling paid THEN it is paid and the message has no value`() =
        runTest {
            val viewModel = viewModel("dollar")

            viewModel.togglePaid()

            assertTrue(transactions.get("dollar")!!.settled)
            assertEquals(TransactionMessage.MarkedPaid, messenger.shown.single().message)
        }
}
