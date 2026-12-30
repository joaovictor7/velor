package app.velor.feature.accounts.presentation.ui.detail.viewmodel

import app.velor.core.domain.finance.usecase.OverduePayment
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.Flow
import app.velor.feature.accounts.presentation.message.AccountMessage
import app.velor.core.designsystem.component.ledger.LedgerEntryStatus
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.model.AmountInput
import app.velor.core.domain.finance.model.FinancialAccount
import app.cash.turbine.test
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.usecase.AdjustAccountBalanceUseCase
import app.velor.core.domain.finance.usecase.ArchiveAccountUseCase
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.accounts.AccountEditNavKey
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.domain.finance.usecase.SettleEntryUseCase
import app.velor.core.domain.finance.usecase.SetTransactionSettledUseCase
import app.velor.core.domain.finance.usecase.UndoSaveTransactionUseCase
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeInstitutionRepository
import app.velor.core.testing.finance.FakeLedgerReadingRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import app.velor.core.testing.finance.SequentialIdGenerator
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.accounts.analytic.screen.AccountDetailScreenAnalytic
import app.velor.core.testing.messaging.RecordingMessenger
import app.velor.feature.accounts.presentation.TEST_NOW
import app.velor.feature.accounts.presentation.TEST_TODAY
import app.velor.feature.accounts.presentation.testAccount
import app.velor.feature.accounts.presentation.testTransaction
import dev.mokkery.MockMode
import dev.mokkery.mock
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

class AccountDetailViewModelTest : BaseTest() {

    private val accounts = FakeFinancialAccountRepository()
    private val transactions = FakeFinancialTransactionRepository()
    private val series = FakeTransactionSeriesRepository()
    private val institutions = FakeInstitutionRepository()
    private val messenger = RecordingMessenger<AccountMessage>()
    private val dispatcher = UnconfinedTestDispatcher()
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)

    private fun viewModel(accountId: String = "a") = AccountDetailViewModel(
        accountId = accountId,
        analyticSender = analyticSender,
        observeLedger = ObserveLedgerUseCase(FakeLedgerReadingRepository(accounts, transactions), clock, dispatcher),
        institutionRepository = institutions,
        transactions = transactions,
        archiveAccount = ArchiveAccountUseCase(accounts, clock),
        adjustAccountBalance = AdjustAccountBalanceUseCase(accounts, transactions, clock, SequentialIdGenerator()),
        categories = FakeCategoryRepository(),
        series = series,
        settleEntry = SettleEntryUseCase(
            SetTransactionSettledUseCase(transactions, accounts, series, clock),
            UndoSaveTransactionUseCase(transactions, clock),
            clock,
        ),
        ids = SequentialIdGenerator(),
        messenger = messenger,
        clock = clock,
        computation = dispatcher,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, AccountDetailScreenAnalytic),
    )

    private suspend fun givenAccount(balanceCents: Long = 10_000L) {
        accounts.upsert(testAccount("a", openingBalanceCents = balanceCents))
    }

    private fun AccountDetailViewModel.type(vararg digits: String) =
        digits.forEach { digit ->
            setAdjustAmount(adjustInput().let { it.typed(it.typedText + digit) })
        }

    private val messages get() = messenger.shown.map { it.message }

    @Test
    fun `GIVEN a stored account WHEN created THEN the detail is ready with balance and no transactions`() = runTest {
        givenAccount()

        val state = viewModel().uiState.value

        assertEquals(DetailStatus.Ready, state.status)
        assertEquals(10_000L, state.account?.balanceCents)
        assertNull(state.adjust)
    }

    @Test
    fun `GIVEN an unknown account WHEN created THEN the detail is not found`() = runTest {
        givenAccount()

        assertEquals(DetailStatus.NotFound, viewModel("missing").uiState.value.status)
    }

    @Test
    fun `GIVEN the current balance WHEN opening the adjustment THEN it starts prefilled with no difference`() =
        runTest {
            givenAccount(balanceCents = -2_500L)
            val viewModel = viewModel()

            viewModel.openAdjust()

            val adjust = assertNotNull(viewModel.uiState.value.adjust)
            assertEquals(2_500L, adjust.input.magnitudeCents)
            assertTrue(adjust.input.negative)
            assertTrue(adjust.input.prefilled)
            assertEquals(0L, adjust.differenceCents)
        }

    @Test
    fun `GIVEN the prefilled balance WHEN typing the first digit THEN it replaces the balance and is shown as typed`() =
        runTest {
            givenAccount()
            val viewModel = viewModel()
            viewModel.openAdjust()

            viewModel.type("1", "5", "0", "0", "0")

            val adjust = assertNotNull(viewModel.uiState.value.adjust)
            assertFalse(adjust.input.prefilled)
            assertEquals(15_000L, adjust.input.cents)
            assertEquals(5_000L, adjust.differenceCents)
        }

    @Test
    fun `GIVEN the sign key WHEN pressed on the prefilled balance THEN the value stays masked`() = runTest {
        givenAccount()
        val viewModel = viewModel()
        viewModel.openAdjust()

        viewModel.setAdjustAmount(viewModel.adjustInput().flipped())

        assertTrue(assertNotNull(viewModel.uiState.value.adjust).input.prefilled)
    }

    @Test
    fun `GIVEN the sign key WHEN pressed on the prefilled balance THEN the difference is shown`() = runTest {
        givenAccount()
        val viewModel = viewModel()
        viewModel.openAdjust()
        assertNull(assertNotNull(viewModel.uiState.value.adjust).shownDifferenceCents)

        viewModel.setAdjustAmount(viewModel.adjustInput().flipped())

        assertEquals(-20_000L, assertNotNull(viewModel.uiState.value.adjust).shownDifferenceCents)
    }

    @Test
    fun `GIVEN the adjustment open WHEN typing and clearing THEN the difference follows the sign`() = runTest {
        givenAccount()
        val viewModel = viewModel()
        viewModel.openAdjust()

        viewModel.type("2", "0", "0", "0")
        viewModel.setAdjustAmount(viewModel.adjustInput().flipped())
        assertEquals(-12_000L, viewModel.uiState.value.adjust?.differenceCents)

        viewModel.setAdjustAmount(viewModel.adjustInput().typed(""))
        assertEquals(-10_000L, viewModel.uiState.value.adjust?.differenceCents)
    }

    @Test
    fun `GIVEN a difference WHEN confirming THEN the adjustment is saved and announced with undo`() = runTest {
        givenAccount()
        val viewModel = viewModel()
        viewModel.openAdjust()
        viewModel.type("1", "5", "0", "0", "0")

        viewModel.confirmAdjust()

        val adjustment = transactions.stored.single()
        assertEquals(TransactionType.ADJUSTMENT, adjustment.type)
        assertEquals(5_000L, adjustment.amountCents)
        assertNull(viewModel.uiState.value.adjust)
        assertEquals(15_000L, viewModel.uiState.value.account?.balanceCents)
        assertEquals(listOf(AccountMessage.BalanceAdjusted), messages)

        messenger.shown.single().undo?.invoke()
        assertTrue(transactions.stored.isEmpty())
        assertEquals(10_000L, viewModel.uiState.value.account?.balanceCents)
    }

    @Test
    fun `GIVEN no difference WHEN confirming THEN nothing is written`() = runTest {
        givenAccount()
        val viewModel = viewModel()
        viewModel.openAdjust()

        viewModel.confirmAdjust()

        assertTrue(transactions.stored.isEmpty())
        assertNotNull(viewModel.uiState.value.adjust)
    }

    @Test
    fun `GIVEN the adjustment open WHEN dismissing THEN it closes without writing`() = runTest {
        givenAccount()
        val viewModel = viewModel()
        viewModel.openAdjust()
        viewModel.type("1")

        viewModel.dismissAdjust()

        assertNull(viewModel.uiState.value.adjust)
        assertTrue(transactions.stored.isEmpty())
    }

    @Test
    fun `GIVEN the write fails WHEN confirming the adjustment THEN it reports the failure and keeps what was typed`() =
        runTest {
            givenAccount()
            val viewModel = viewModel()
            viewModel.openAdjust()
            viewModel.type("1", "5", "0", "0", "0")
            transactions.failure = IllegalStateException("disk")

            viewModel.confirmAdjust()

            assertEquals(listOf(AccountMessage.Failed), messages)
            val adjust = assertNotNull(viewModel.uiState.value.adjust)
            assertFalse(adjust.saving)
            assertEquals(15_000L, adjust.input.cents)
        }

    @Test
    fun `GIVEN an active account WHEN toggling the archive THEN it is archived with undo and then brought back`() =
        runTest {
            givenAccount()
            val viewModel = viewModel()

            viewModel.toggleArchive()
            assertEquals(listOf(AccountMessage.Archived), messages)
            assertTrue(viewModel.uiState.value.account!!.archived)
            assertFalse(viewModel.uiState.value.busy)

            messenger.shown.last().undo?.invoke()
            assertFalse(viewModel.uiState.value.account!!.archived)

            viewModel.toggleArchive()
            viewModel.toggleArchive()
            assertEquals(
                listOf(AccountMessage.Archived, AccountMessage.Archived, AccountMessage.Unarchived),
                messages,
            )
        }

    @Test
    fun `GIVEN the write fails WHEN archiving THEN it reports the failure and is not left busy`() = runTest {
        givenAccount()
        val viewModel = viewModel()
        accounts.failure = IllegalStateException("disk")

        viewModel.toggleArchive()

        assertEquals(listOf(AccountMessage.Failed), messages)
        assertFalse(viewModel.uiState.value.busy)
        assertFalse(viewModel.uiState.value.account!!.archived)
    }

    @Test
    fun `GIVEN the ledger fails WHEN created THEN the error state shows and retry recovers`() = runTest {
        givenAccount()
        val flaky = object : FinancialAccountRepository by accounts {
            var fail = true

            override fun observeAll(): Flow<List<FinancialAccount>> =
                if (fail) flow { error("disk") } else accounts.observeAll()
        }
        val viewModel = AccountDetailViewModel(
            accountId = "a",
            analyticSender = analyticSender,
            observeLedger = ObserveLedgerUseCase(FakeLedgerReadingRepository(flaky, transactions), clock, dispatcher),
            institutionRepository = institutions,
            transactions = transactions,
            archiveAccount = ArchiveAccountUseCase(accounts, clock),
            adjustAccountBalance = AdjustAccountBalanceUseCase(accounts, transactions, clock, SequentialIdGenerator()),
            categories = FakeCategoryRepository(),
            series = series,
            settleEntry = SettleEntryUseCase(
                SetTransactionSettledUseCase(transactions, accounts, series, clock),
                UndoSaveTransactionUseCase(transactions, clock),
                clock,
            ),
            ids = SequentialIdGenerator(),
            messenger = messenger,
            clock = clock,
            computation = dispatcher,
            asyncTaskUtils = AsyncTaskUtils(analyticSender, AccountDetailScreenAnalytic),
        )
        assertEquals(DetailStatus.Error, viewModel.uiState.value.status)

        flaky.fail = false
        viewModel.retry()

        assertEquals(DetailStatus.Ready, viewModel.uiState.value.status)
    }

    @Test
    fun `GIVEN the account WHEN editing THEN navigates to its form`() = runTest {
        givenAccount()
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            viewModel.edit()
            assertEquals(AccountDetailUiEvent.NavigateTo(NavigationModel(AccountEditNavKey("a"))), awaitItem())
        }
    }

    @Test
    fun `GIVEN an account in another currency WHEN created THEN the item and its entries carry that currency`() =
        runTest {
            accounts.upsert(testAccount("a", currency = "USD", openingBalanceCents = 10_000L))
            transactions.upsert(testTransaction("t1", "a", amountCents = -1_500L))

            val state = viewModel().uiState.value

            assertEquals("USD", state.account?.currency)
            assertEquals(listOf("USD"), state.monthEntries.map { it.currencyCode })
        }

    @Test
    fun `GIVEN a transfer between currencies WHEN seen from the destination THEN it shows the amount that arrived`() =
        runTest {
            accounts.upsert(testAccount("a", currency = "USD", openingBalanceCents = 0L))
            accounts.upsert(testAccount("b", currency = "BRL", openingBalanceCents = 100_000L))
            transactions.upsert(
                FinancialTransaction(
                    id = "tr",
                    type = TransactionType.TRANSFER,
                    amountCents = -54_000L,
                    date = TEST_TODAY,
                    settled = true,
                    accountId = "b",
                    counterAccountId = "a",
                    counterAmountCents = 10_000L,
                    createdAt = TEST_NOW,
                    updatedAt = TEST_NOW,
                ),
            )

            val entry = viewModel("a").uiState.value.monthEntries.single()
            val origin = viewModel("b").uiState.value.monthEntries.single()

            assertEquals(10_000L, entry.amountCents)
            assertEquals("USD", entry.currencyCode)
            assertEquals(-54_000L, origin.amountCents)
            assertEquals("BRL", origin.currencyCode)
        }

    @Test
    fun `GIVEN an account in another currency WHEN adjusting the balance THEN the sheet works in that currency`() =
        runTest {
            accounts.upsert(testAccount("a", currency = "EUR", openingBalanceCents = 10_000L))
            val viewModel = viewModel()
            viewModel.openAdjust()

            viewModel.type("1", "2", "0", "0", "0")

            val state = viewModel.uiState.value
            assertEquals("EUR", state.account?.currency)
            assertEquals(2_000L, assertNotNull(state.adjust).differenceCents)
            viewModel.confirmAdjust()
            assertEquals("EUR", accounts.stored.single().currency)
            assertEquals(listOf("EUR"), transactions.stored.map { it.currency })
        }

    @Test
    fun `GIVEN a marked installment of last month WHEN opening THEN it is in its own group and leaves the list`() =
        runTest {
            givenAccount()
            transactions.upsert(
                testTransaction("last", "a", date = LocalDate(2026, 5, 20), settled = false)
                    .copy(onNextStatement = true, seriesId = "s", installmentNumber = 1),
            )
            transactions.upsert(
                testTransaction("next", "a", date = LocalDate(2026, 6, 10), settled = false)
                    .copy(onNextStatement = true, seriesId = "s", installmentNumber = 2),
            )
            val viewModel = viewModel()

            val state = viewModel.uiState.value
            assertEquals(listOf("next"), state.monthEntries.map { it.id })
            assertEquals(listOf("last"), state.groupEntries.map { it.id })
            assertEquals(YearMonth(2026, 5), state.groupPurchaseMonth)
            assertEquals(LedgerEntryStatus.Pending, state.groupEntries.single().status)
            assertTrue(state.groupEntries.single().canPay)
            assertEquals(-1_000L, state.groupTotalCents)
        }

    @Test
    fun `GIVEN an account out of the totals WHEN opening the detail THEN the group still has its total`() =
        runTest {
            accounts.upsert(testAccount("a", includeInTotal = false))
            transactions.upsert(
                testTransaction("last", "a", amountCents = -4_000L, date = LocalDate(2026, 5, 20), settled = false)
                    .copy(onNextStatement = true, seriesId = "s", installmentNumber = 1),
            )

            val state = viewModel().uiState.value

            assertEquals(-4_000L, state.groupTotalCents)
        }

    private suspend fun givenPaidAndPending() {
        givenAccount()
        transactions.upsert(testTransaction("paid", "a"))
        transactions.upsert(testTransaction("pending", "a", date = TEST_TODAY, settled = false))
    }

    @Test
    fun `GIVEN a paid entry WHEN marking it pending THEN undo restores the exact payment`() = runTest {
        givenPaidAndPending()
        val viewModel = viewModel()

        viewModel.markEntryPending("paid")

        assertFalse(transactions.get("paid")!!.settled)
        assertEquals(listOf(AccountMessage.EntryPending), messenger.shown.map { it.message })
        messenger.shown.single().undo?.invoke()
        assertEquals(TEST_TODAY, transactions.get("paid")!!.date)
        assertTrue(transactions.get("paid")!!.settled)
    }

    @Test
    fun `GIVEN a pending entry WHEN marking it pending THEN nothing is written or announced`() = runTest {
        givenPaidAndPending()
        val viewModel = viewModel()

        viewModel.markEntryPending("pending")

        assertFalse(transactions.get("pending")!!.settled)
        assertTrue(messenger.shown.isEmpty())
    }

    @Test
    fun `GIVEN an entry just paid WHEN a tap asks for pending at once THEN the payment stays`() = runTest {
        givenPaidAndPending()
        val viewModel = viewModel()

        viewModel.payEntry("pending")
        viewModel.markEntryPending("pending")

        assertEquals(TEST_TODAY, transactions.get("pending")!!.date)
        assertTrue(transactions.get("pending")!!.settled)
        assertEquals(listOf(AccountMessage.EntryPaid), messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN an entry just marked pending WHEN a tap asks to pay at once THEN it stays pending`() = runTest {
        givenPaidAndPending()
        val viewModel = viewModel()

        viewModel.markEntryPending("paid")
        viewModel.payEntry("paid")

        assertFalse(transactions.get("paid")!!.settled)
        assertEquals(listOf(AccountMessage.EntryPending), messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN an installment paid ahead WHEN marking it pending THEN undo brings the payment back`() = runTest {
        givenPaidAndPending()
        transactions.upsert(
            testTransaction("ahead", "a", date = LocalDate(2026, 7, 10))
                .copy(settled = true, seriesId = "s", installmentNumber = 2),
        )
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
        givenPaidAndPending()
        transactions.upsert(transactions.get("paid")!!.copy(id = "adjust", type = TransactionType.ADJUSTMENT))
        val viewModel = viewModel()

        viewModel.markEntryPending("adjust")

        assertEquals(TEST_TODAY, transactions.get("adjust")!!.date)
        assertTrue(transactions.get("adjust")!!.settled)
        assertEquals(listOf(AccountMessage.Failed), messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN an overdue entry WHEN paying THEN it asks and nothing is written until it is answered`() = runTest {
        givenAccount()
        transactions.upsert(testTransaction("late", "a", date = LocalDate(2026, 6, 1), settled = false))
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
        givenAccount()
        transactions.upsert(testTransaction("late", "a", date = LocalDate(2026, 6, 1), settled = false))
        val viewModel = viewModel()
        viewModel.payEntry("late")

        viewModel.confirmOverduePayment(OverduePayment.ON_ITS_DATE)
        viewModel.confirmOverduePayment(OverduePayment.TODAY)

        assertNull(viewModel.uiState.value.overduePayment)
        assertEquals(LocalDate(2026, 6, 1), transactions.get("late")?.date)
        assertTrue(transactions.get("late")!!.settled)
        assertEquals(listOf(AccountMessage.EntryPaid), messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN the date was asked WHEN answering today THEN it moves to today and undo restores it`() = runTest {
        givenAccount()
        transactions.upsert(testTransaction("late", "a", date = LocalDate(2026, 6, 1), settled = false))
        val viewModel = viewModel()
        viewModel.payEntry("late")

        viewModel.confirmOverduePayment(OverduePayment.TODAY)

        assertEquals(TEST_TODAY, transactions.get("late")?.date)
        assertTrue(transactions.get("late")!!.settled)
        assertEquals(listOf(AccountMessage.EntryPaidToday), messenger.shown.map { it.message })
        messenger.shown.single().undo?.invoke()
        assertEquals(LocalDate(2026, 6, 1), transactions.get("late")?.date)
        assertFalse(transactions.get("late")!!.settled)
    }

    @Test
    fun `GIVEN the date was asked WHEN the entry goes away or stops being overdue THEN the question closes`() = runTest {
        givenAccount()
        transactions.upsert(testTransaction("late", "a", date = LocalDate(2026, 6, 1), settled = false))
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

    private suspend fun givenInstallment(
        id: String,
        amountCents: Long,
        date: LocalDate = TEST_TODAY,
        excludedFromTotals: Boolean = false,
        onNextStatement: Boolean = false,
        settled: Boolean = true,
    ) = transactions.upsert(
        testTransaction(id, "a", amountCents = amountCents, date = date, settled = settled).copy(
            seriesId = "s-$id",
            installmentNumber = 1,
            excludedFromTotals = excludedFromTotals,
            onNextStatement = onNextStatement,
        ),
    )

    private suspend fun givenStatementAccount(closingDay: Int?) = accounts.upsert(
        testAccount("a", settleInstallmentsFrom = LocalDate(2026, 1, 1), statementClosingDay = closingDay),
    )

    @Test
    fun `GIVEN installments and a plain expense WHEN created THEN only the installments are counted and summed`() =
        runTest {
            givenStatementAccount(closingDay = 25)
            givenInstallment("one", -1_000L)
            givenInstallment("left-out", -500L, excludedFromTotals = true)
            transactions.upsert(testTransaction("plain", "a", amountCents = -9_000L))

            val installments = viewModel().uiState.value.installments

            assertEquals(MonthInstallments(count = 2, totalCents = 1_500L), installments)
        }

    @Test
    fun `GIVEN an account without a closing day WHEN it has installments THEN the block is hidden`() = runTest {
        givenStatementAccount(closingDay = null)
        givenInstallment("one", -1_000L)

        assertNull(viewModel().uiState.value.installments)
    }

    @Test
    fun `GIVEN an account without statement WHEN it has installments THEN the block is hidden`() = runTest {
        givenAccount()
        givenInstallment("one", -1_000L)

        assertNull(viewModel().uiState.value.installments)
    }

    @Test
    fun `GIVEN an installment on the next statement WHEN moving month THEN list and block follow the chosen one`() =
        runTest {
            givenStatementAccount(closingDay = 25)
            givenInstallment("next", -700L, onNextStatement = true)
            val viewModel = viewModel()
            val current = assertNotNull(viewModel.uiState.value.month)

            assertNull(viewModel.uiState.value.installments)

            viewModel.nextMonth()
            assertEquals(1, viewModel.uiState.value.installments?.count)
            assertEquals(listOf("next"), viewModel.uiState.value.entries.map { it.id })

            viewModel.previousMonth()
            assertEquals(current, viewModel.uiState.value.month)

            viewModel.selectMonth(YearMonth(2026, 1))
            assertEquals(YearMonth(2026, 1), viewModel.uiState.value.month)
            assertTrue(viewModel.uiState.value.entries.isEmpty())
        }

    @Test
    fun `GIVEN a December purchase on the next statement WHEN moving to January THEN December badges the next statement and January holds it pending`() =
        runTest {
            givenStatementAccount(closingDay = 25)
            givenInstallment("next", -700L, date = LocalDate(2026, 12, 28), onNextStatement = true, settled = false)
            val viewModel = viewModel()

            viewModel.selectMonth(YearMonth(2026, 12))
            assertEquals(LedgerEntryStatus.NextInvoice, viewModel.statusOf("next"))

            viewModel.selectMonth(YearMonth(2027, 1))
            assertEquals(LedgerEntryStatus.PendingOnInvoice, viewModel.statusOf("next"))
        }

    @Test
    fun `GIVEN a November installment counting in December WHEN seen in November THEN it keeps the badge`() =
        runTest {
            clock.today = LocalDate(2026, 12, 25)
            givenStatementAccount(closingDay = 25)
            givenInstallment("next", -700L, date = LocalDate(2026, 11, 28), onNextStatement = true, settled = false)
            val viewModel = viewModel()

            viewModel.selectMonth(YearMonth(2026, 11))

            assertEquals(LedgerEntryStatus.NextInvoicePaid, viewModel.statusOf("next"))
        }

    private fun AccountDetailViewModel.statusOf(id: String) =
        with(uiState.value) { monthEntries + groupEntries }.single { it.id == id }.status

    private fun AccountDetailViewModel.adjustInput() = requireNotNull(uiState.value.adjust).input

    private fun AmountInput.flipped() =
        typed(if (typedText.startsWith("-")) typedText.drop(1) else "-$typedText")
}
