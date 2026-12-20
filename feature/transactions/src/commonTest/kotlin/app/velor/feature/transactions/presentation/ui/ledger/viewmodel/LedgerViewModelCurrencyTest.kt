package app.velor.feature.transactions.presentation.ui.ledger.viewmodel

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.designsystem.component.currency.CurrencyAmount
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.GenericEntryTitles
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.SettleEntryUseCase
import app.velor.core.domain.finance.usecase.SetTransactionSettledUseCase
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
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class LedgerViewModelCurrencyTest : BaseTest() {

    private val earlier = LocalDate(2026, 6, 10)
    private val accounts = FakeFinancialAccountRepository(
        listOf(
            testAccount("brl").copy(openingBalanceCents = 10_000L),
            testAccount("usd", currency = "USD").copy(openingBalanceCents = 5_000L),
        ),
    )
    private val categories = FakeCategoryRepository(
        listOf(testCategory("food"), testCategory("pay", CategoryFlow.INCOME)),
    )
    private val transactions = FakeFinancialTransactionRepository(emptyList())
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val messenger = RecordingMessenger<TransactionMessage>()
    private val dispatcher = UnconfinedTestDispatcher()
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)

    private fun viewModel(principal: Flow<String> = flowOf("BRL")) = LedgerViewModel(
        key = null,
        analyticSender = analyticSender,
        observeLedger = ObserveLedgerUseCase(
            FakeLedgerReadingRepository(accounts, transactions),
            clock,
            dispatcher,
            principalCurrency = principal,
        ),
        categories = categories,
        series = FakeTransactionSeriesRepository(),
        institutions = FakeInstitutionRepository(),
        settleEntry = SettleEntryUseCase(
            SetTransactionSettledUseCase(transactions, accounts, clock),
            UndoSaveTransactionUseCase(transactions, clock),
            clock,
        ),
        messenger = messenger,
        clock = clock,
        entryTitles = { GenericEntryTitles(transfer = "Transferencia", adjustment = "Ajuste") },
        computation = dispatcher,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, LedgerScreenAnalytic),
    )

    private fun LedgerViewModel.header(date: LocalDate) = uiState.value.items
        .filterIsInstance<LedgerListItem.DayHeader>().single { it.date == date }

    private fun LedgerViewModel.entry(id: String) = uiState.value.items
        .filterIsInstance<LedgerListItem.Entry>().single { it.entry.id == id }.entry

    @Test
    fun `GIVEN entries in two currencies WHEN opening THEN each entry is in the currency of its account`() = runTest {
        transactions.upsert(testTransaction("real", accountId = "brl", date = earlier, settledOn = earlier))
        transactions.upsert(
            testTransaction("dollar", accountId = "usd", date = earlier, settledOn = earlier, currency = "USD"),
        )

        val viewModel = viewModel()

        assertEquals("BRL", viewModel.entry("real").currencyCode)
        assertEquals("USD", viewModel.entry("dollar").currencyCode)
    }

    @Test
    fun `GIVEN a day with both currencies WHEN opening THEN the principal total comes first and the other is listed`() =
        runTest {
            transactions.upsert(
                testTransaction("real", accountId = "brl", amountCents = -2_000L, date = earlier, settledOn = earlier),
            )
            transactions.upsert(
                testTransaction(
                    "dollar", accountId = "usd", amountCents = -700L, date = earlier, settledOn = earlier,
                    currency = "USD",
                ),
            )

            val header = viewModel().header(earlier)

            assertEquals(-2_000L, header.totalCents)
            assertEquals(listOf(CurrencyAmount(cents = -700L, currencyCode = "USD")), header.otherTotals)
        }

    @Test
    fun `GIVEN a day with only another currency WHEN opening THEN the principal total is empty`() = runTest {
        transactions.upsert(
            testTransaction(
                "dollar", accountId = "usd", amountCents = -700L, date = earlier, settledOn = earlier,
                currency = "USD",
            ),
        )

        val header = viewModel().header(earlier)

        assertNull(header.totalCents)
        assertEquals(listOf(CurrencyAmount(cents = -700L, currencyCode = "USD")), header.otherTotals)
    }

    @Test
    fun `GIVEN only the principal currency WHEN opening THEN no other total and no scope note`() = runTest {
        accounts.delete("usd", TEST_NOW)
        transactions.upsert(testTransaction("real", accountId = "brl", date = earlier, settledOn = earlier))

        val viewModel = viewModel()

        assertTrue(viewModel.header(earlier).otherTotals.isEmpty())
        assertFalse(viewModel.uiState.value.hasOtherCurrencies)
    }

    @Test
    fun `GIVEN accounts in two currencies WHEN opening THEN balance and month result count only the principal`() =
        runTest {
            transactions.upsert(
                testTransaction(
                    "income", accountId = "brl", type = TransactionType.INCOME, amountCents = 3_000L,
                    categoryId = "pay",
                ),
            )
            transactions.upsert(
                testTransaction("dollar", accountId = "usd", amountCents = -900L, currency = "USD"),
            )

            val state = viewModel().uiState.value

            assertEquals("BRL", state.currencyCode)
            assertEquals(13_000L, state.balanceCents)
            assertEquals(3_000L, state.resultCents)
            assertTrue(state.hasOtherCurrencies)
        }

    @Test
    fun `GIVEN another principal currency WHEN opening THEN the summary and the today balance use it`() = runTest {
        transactions.upsert(
            testTransaction("dollar", accountId = "usd", amountCents = -900L, currency = "USD"),
        )
        transactions.upsert(testTransaction("real", accountId = "brl", amountCents = -400L))

        val viewModel = viewModel(principal = flowOf("USD"))

        val state = viewModel.uiState.value
        assertEquals("USD", state.currencyCode)
        assertEquals(4_100L, state.balanceCents)
        assertEquals(-900L, state.resultCents)
        val today = viewModel.header(TEST_TODAY)
        assertEquals(-900L, today.totalCents)
        assertEquals(listOf(CurrencyAmount(cents = -400L, currencyCode = "BRL")), today.otherTotals)
    }

    @Test
    fun `GIVEN the principal changing WHEN it changes THEN the summary is rebuilt in the new currency`() = runTest {
        transactions.upsert(testTransaction("real", accountId = "brl", amountCents = -400L))
        val principal = MutableStateFlow("BRL")
        val viewModel = viewModel(principal)
        assertEquals(-400L, viewModel.uiState.value.resultCents)

        principal.value = "USD"

        assertEquals("USD", viewModel.uiState.value.currencyCode)
        assertEquals(0L, viewModel.uiState.value.resultCents)
    }

    @Test
    fun `GIVEN a transfer between currencies WHEN opening THEN the neutral row is in the currency of the origin`() =
        runTest {
            transactions.upsert(
                testTransaction(
                    "move", accountId = "brl", type = TransactionType.TRANSFER, counterAccountId = "usd",
                    amountCents = -5_000L, counterAmountCents = 1_000L, categoryId = null,
                ),
            )

            val entry = viewModel().entry("move")

            assertEquals("BRL", entry.currencyCode)
            assertEquals(5_000L, entry.amountCents)
        }

    @Test
    fun `GIVEN a pending entry in another currency WHEN paying it THEN it is marked as paid`() = runTest {
        transactions.upsert(
            testTransaction("dollar", accountId = "usd", settledOn = null, currency = "USD", date = TEST_TODAY),
        )
        val viewModel = viewModel()

        viewModel.payEntry("dollar")

        assertEquals(TransactionMessage.MarkedPaid, messenger.shown.single().message)
        assertEquals(TEST_TODAY, transactions.get("dollar")?.settledOn)
    }

    @Test
    fun `GIVEN an account in another currency out of the total WHEN opening THEN the scope note still applies`() =
        runTest {
            accounts.upsert(testAccount("usd", currency = "USD").copy(includeInTotal = false))

            assertTrue(viewModel().uiState.value.hasOtherCurrencies)
        }
}
