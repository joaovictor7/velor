package app.velor.feature.transactions.presentation.ui.ledger.viewmodel

import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.rule.CurrencyAmount
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.GenericEntryTitles
import app.velor.core.domain.finance.rule.StatementFilter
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

    private fun LedgerViewModel.header(date: LocalDate) = content.items
        .filterIsInstance<LedgerListItem.DayHeader>().single { it.date == date }

    private fun LedgerViewModel.entry(id: String) = content.items
        .filterIsInstance<LedgerListItem.Entry>().single { it.entry.id == id }.entry

    @Test
    fun `GIVEN entries in two currencies WHEN opening THEN each entry is in the currency of its account`() = runTest {
        transactions.upsert(testTransaction("real", accountId = "brl", date = earlier, settled = true))
        transactions.upsert(
            testTransaction("dollar", accountId = "usd", date = earlier, settled = true, currency = "USD"),
        )

        val viewModel = viewModel()

        assertEquals("BRL", viewModel.entry("real").currencyCode)
        assertEquals("USD", viewModel.entry("dollar").currencyCode)
    }

    @Test
    fun `GIVEN a day with both currencies WHEN opening THEN the principal total comes first and the other is listed`() =
        runTest {
            transactions.upsert(
                testTransaction("real", accountId = "brl", amountCents = -2_000L, date = earlier, settled = true),
            )
            transactions.upsert(
                testTransaction(
                    "dollar", accountId = "usd", amountCents = -700L, date = earlier, settled = true,
                    currency = "USD",
                ),
            )

            val header = viewModel().header(earlier)

            assertEquals(-2_000L, header.totalCents)
            assertEquals(listOf(CurrencyAmount(currency = "USD", cents = -700L)), header.otherTotals)
        }

    @Test
    fun `GIVEN a day with only another currency WHEN opening THEN the principal total is empty`() = runTest {
        transactions.upsert(
            testTransaction(
                "dollar", accountId = "usd", amountCents = -700L, date = earlier, settled = true,
                currency = "USD",
            ),
        )

        val header = viewModel().header(earlier)

        assertNull(header.totalCents)
        assertEquals(listOf(CurrencyAmount(currency = "USD", cents = -700L)), header.otherTotals)
    }

    @Test
    fun `GIVEN only the principal currency WHEN opening THEN no other total and no scope note`() = runTest {
        accounts.delete("usd", TEST_NOW)
        transactions.upsert(testTransaction("real", accountId = "brl", date = earlier, settled = true))

        val viewModel = viewModel()

        assertTrue(viewModel.header(earlier).otherTotals.isEmpty())
        assertFalse(viewModel.content.hasOtherCurrencies)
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

            val viewModel = viewModel()

            val state = viewModel.uiState.value
            assertEquals("BRL", state.loaded.currencyCode)
            assertEquals(13_000L, viewModel.header(TEST_TODAY).balanceCents)
            assertEquals(3_000L, state.loaded.resultCents)
            assertTrue(state.loaded.hasOtherCurrencies)
        }

    @Test
    fun `GIVEN entries on other days WHEN opening THEN only the day of today has the balance`() = runTest {
        transactions.upsert(testTransaction("before", accountId = "brl", date = earlier, settled = true))
        transactions.upsert(testTransaction("today", accountId = "brl", date = TEST_TODAY, settled = true))

        val headers = viewModel().content.items.filterIsInstance<LedgerListItem.DayHeader>()

        assertTrue(headers.single { it.date == TEST_TODAY }.balanceCents != null)
        assertNull(headers.single { it.date == earlier }.balanceCents)
    }

    @Test
    fun `GIVEN another principal currency WHEN opening THEN the summary and the today balance use it`() = runTest {
        transactions.upsert(
            testTransaction("dollar", accountId = "usd", amountCents = -900L, currency = "USD"),
        )
        transactions.upsert(testTransaction("real", accountId = "brl", amountCents = -400L))

        val viewModel = viewModel(principal = flowOf("USD"))

        val state = viewModel.uiState.value
        assertEquals("USD", state.loaded.currencyCode)
        assertEquals(4_100L, viewModel.header(TEST_TODAY).balanceCents)
        assertEquals(-900L, state.loaded.resultCents)
        assertEquals(900L, state.loaded.expenseCents)
        val today = viewModel.header(TEST_TODAY)
        assertEquals(-900L, today.totalCents)
        assertEquals(listOf(CurrencyAmount(currency = "BRL", cents = -400L)), today.otherTotals)
    }

    @Test
    fun `GIVEN the principal changing WHEN it changes THEN the summary is rebuilt in the new currency`() = runTest {
        transactions.upsert(testTransaction("real", accountId = "brl", amountCents = -400L))
        val principal = MutableStateFlow("BRL")
        val viewModel = viewModel(principal)
        assertEquals(-400L, viewModel.content.resultCents)

        principal.value = "USD"

        assertEquals("USD", viewModel.content.currencyCode)
        assertEquals(0L, viewModel.content.resultCents)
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
            testTransaction("dollar", accountId = "usd", settled = false, currency = "USD", date = TEST_TODAY),
        )
        val viewModel = viewModel()

        viewModel.payEntry("dollar")

        assertEquals(TransactionMessage.MarkedPaid, messenger.shown.single().message)
        assertEquals(TEST_TODAY, transactions.get("dollar")!!.date)
        assertTrue(transactions.get("dollar")!!.settled)
    }

    @Test
    fun `GIVEN an account in another currency out of the total without entries WHEN opening THEN there is no note`() =
        runTest {
            accounts.upsert(
                testAccount("usd", currency = "USD").copy(includeInTotal = false, openingBalanceCents = 5_000L),
            )

            assertFalse(viewModel().content.hasOtherCurrencies)
        }

    @Test
    fun `GIVEN a foreign account without balance or entries WHEN opening THEN there is no note`() = runTest {
        accounts.upsert(testAccount("usd", currency = "USD"))

        assertFalse(viewModel().content.hasOtherCurrencies)
    }

    @Test
    fun `GIVEN a negative balance in another currency WHEN opening THEN the note shows`() = runTest {
        accounts.upsert(testAccount("usd", currency = "USD").copy(openingBalanceCents = -100L))

        assertTrue(viewModel().content.hasOtherCurrencies)
    }

    @Test
    fun `GIVEN a foreign balance WHEN opening a month without the balance of today THEN there is no note`() = runTest {
        accounts.upsert(testAccount("usd", currency = "USD").copy(openingBalanceCents = 5_000L))
        val viewModel = viewModel()
        assertTrue(viewModel.content.hasOtherCurrencies)

        viewModel.previousMonth()

        assertFalse(viewModel.content.hasOtherCurrencies)
    }

    @Test
    fun `GIVEN a foreign balance WHEN searching main currency entries THEN the note returns after it`() = runTest {
        transactions.upsert(testTransaction("real", accountId = "brl", date = earlier).copy(description = "mercado"))
        val viewModel = viewModel()
        viewModel.toggleSearch()

        viewModel.setQuery("mercado")
        testScheduler.advanceUntilIdle()
        assertFalse(viewModel.content.hasOtherCurrencies)

        viewModel.setQuery("")
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.content.hasOtherCurrencies)
    }

    @Test
    fun `GIVEN a zeroed foreign account with an entry only in another month WHEN opening THEN there is no note`() =
        runTest {
            accounts.upsert(testAccount("usd", currency = "USD").copy(openingBalanceCents = 1_000L))
            storeDollar(date = LocalDate(2026, 5, 10))

            assertFalse(viewModel().content.hasOtherCurrencies)
        }

    private suspend fun archiveDollars() =
        accounts.upsert(testAccount("usd", currency = "USD").copy(archivedAt = TEST_NOW))

    private suspend fun storeDollar(date: LocalDate = earlier, settled: Boolean = true) = transactions.upsert(
        testTransaction("dollar", accountId = "usd", date = date, settled = settled, currency = "USD")
            .copy(description = "hotel"),
    )

    @Test
    fun `GIVEN an archived foreign account without entries in the month WHEN opening THEN there is no note`() = runTest {
        archiveDollars()
        storeDollar(date = LocalDate(2026, 5, 10))
        val viewModel = viewModel()

        assertFalse(viewModel.content.hasOtherCurrencies)

        viewModel.previousMonth()
        assertTrue(viewModel.content.hasOtherCurrencies)

        viewModel.nextMonth()
        assertFalse(viewModel.content.hasOtherCurrencies)
    }

    @Test
    fun `GIVEN an archived foreign account with an entry in the month WHEN opening THEN the note shows`() = runTest {
        archiveDollars()
        storeDollar()

        assertTrue(viewModel().content.hasOtherCurrencies)
    }

    @Test
    fun `GIVEN a transfer into an archived foreign account WHEN opening THEN the note shows`() = runTest {
        archiveDollars()
        transactions.upsert(
            testTransaction(
                "move", accountId = "brl", type = TransactionType.TRANSFER, counterAccountId = "usd",
                amountCents = -5_000L, counterAmountCents = 1_000L, categoryId = null,
            ),
        )

        assertTrue(viewModel().content.hasOtherCurrencies)
    }

    @Test
    fun `GIVEN only a paid foreign entry WHEN looking at what to resolve THEN there is no note`() = runTest {
        archiveDollars()
        storeDollar()
        val viewModel = viewModel()

        viewModel.selectFilter(StatementFilter.TO_RESOLVE)
        assertFalse(viewModel.content.hasOtherCurrencies)

        viewModel.selectFilter(StatementFilter.ALL)
        assertTrue(viewModel.content.hasOtherCurrencies)
    }

    @Test
    fun `GIVEN an overdue foreign entry WHEN looking at what to resolve THEN the note shows`() = runTest {
        archiveDollars()
        storeDollar(settled = false)
        val viewModel = viewModel()

        viewModel.selectFilter(StatementFilter.TO_RESOLVE)

        assertTrue(viewModel.content.hasOtherCurrencies)
    }

    @Test
    fun `GIVEN a search that leaves the foreign entry out WHEN typing THEN the note follows the list`() = runTest {
        archiveDollars()
        storeDollar()
        transactions.upsert(testTransaction("real", accountId = "brl", date = earlier).copy(description = "mercado"))
        val viewModel = viewModel()
        viewModel.toggleSearch()

        viewModel.setQuery("mercado")
        testScheduler.advanceUntilIdle()
        assertFalse(viewModel.content.hasOtherCurrencies)

        viewModel.setQuery("hotel")
        testScheduler.advanceUntilIdle()
        assertTrue(viewModel.content.hasOtherCurrencies)
    }

    @Test
    fun `GIVEN the income filter WHEN the month has a foreign expense THEN the note stays`() = runTest {
        archiveDollars()
        storeDollar()
        val viewModel = viewModel()

        viewModel.selectFilter(StatementFilter.INCOME)

        assertTrue(viewModel.content.hasOtherCurrencies)
    }
}
