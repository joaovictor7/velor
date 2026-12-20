package app.velor.feature.accounts.presentation.ui.detail.viewmodel

import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.Flow
import app.velor.feature.accounts.presentation.message.AccountMessage
import app.velor.core.designsystem.component.ledger.LedgerEntryStatus
import app.velor.core.domain.finance.rule.SeriesWrite
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.FinancialAccount
import app.cash.turbine.test
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.AmountKey
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.usecase.AdjustAccountBalanceUseCase
import app.velor.core.domain.finance.usecase.ArchiveAccountUseCase
import app.velor.core.domain.finance.usecase.DeleteAccountUseCase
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
        accounts = accounts,
        transactions = transactions,
        deleteAccount = DeleteAccountUseCase(accounts, transactions, series, clock),
        archiveAccount = ArchiveAccountUseCase(accounts, clock),
        adjustAccountBalance = AdjustAccountBalanceUseCase(accounts, transactions, clock, SequentialIdGenerator()),
        categories = FakeCategoryRepository(),
        series = series,
        settleEntry = SettleEntryUseCase(
            SetTransactionSettledUseCase(transactions, accounts, clock),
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
        digits.forEach { pressAdjustKey(AmountKey.Digits(it)) }

    private val messages get() = messenger.shown.map { it.message }

    @Test
    fun `GIVEN a stored account WHEN created THEN the detail is ready with balance and no transactions`() = runTest {
        givenAccount()

        val state = viewModel().uiState.value

        assertEquals(DetailStatus.Ready, state.status)
        assertEquals(10_000L, state.account?.balanceCents)
        assertTrue(state.canDelete)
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

        viewModel.pressAdjustKey(AmountKey.ToggleSign)

        assertTrue(assertNotNull(viewModel.uiState.value.adjust).input.prefilled)
    }

    @Test
    fun `GIVEN the sign key WHEN pressed on the prefilled balance THEN the difference is shown`() = runTest {
        givenAccount()
        val viewModel = viewModel()
        viewModel.openAdjust()
        assertNull(assertNotNull(viewModel.uiState.value.adjust).shownDifferenceCents)

        viewModel.pressAdjustKey(AmountKey.ToggleSign)

        assertEquals(-20_000L, assertNotNull(viewModel.uiState.value.adjust).shownDifferenceCents)
    }

    @Test
    fun `GIVEN the adjustment open WHEN typing and clearing THEN the difference follows the sign`() = runTest {
        givenAccount()
        val viewModel = viewModel()
        viewModel.openAdjust()

        viewModel.type("2", "0", "0", "0")
        viewModel.pressAdjustKey(AmountKey.ToggleSign)
        assertEquals(-12_000L, viewModel.uiState.value.adjust?.differenceCents)

        viewModel.pressAdjustKey(AmountKey.Clear)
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
    fun `GIVEN an unreadable entry in the account WHEN confirming the adjustment THEN it warns and keeps what was typed`() =
        runTest {
            givenAccount()
            val viewModel = viewModel()
            viewModel.openAdjust()
            viewModel.type("1", "5", "0", "0", "0")
            transactions.unreadableAccountIds += "a"

            viewModel.confirmAdjust()

            assertEquals(listOf(AccountMessage.UnreadableRecords), messages)
            assertTrue(transactions.stored.isEmpty())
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
    fun `GIVEN an account with transactions WHEN asking to delete THEN the confirmation never opens`() = runTest {
        givenAccount()
        transactions.upsert(testTransaction("t", "a"))
        val viewModel = viewModel()

        viewModel.requestDelete()

        assertFalse(viewModel.uiState.value.canDelete)
        assertFalse(viewModel.uiState.value.deleteConfirmVisible)
    }

    @Test
    fun `GIVEN an account without transactions WHEN confirming the delete THEN it is deleted and Desfazer restores it`() =
        runTest {
            givenAccount()
            val viewModel = viewModel()

            viewModel.requestDelete()
            assertTrue(viewModel.uiState.value.deleteConfirmVisible)
            viewModel.confirmDelete()

            assertEquals(listOf(AccountMessage.Deleted), messages)
            assertTrue(viewModel.uiState.value.closed)
            assertTrue(accounts.stored.isEmpty())
            assertFalse(viewModel.uiState.value.deleteConfirmVisible)
            assertFalse(viewModel.uiState.value.busy)

            messenger.shown.single().undo?.invoke()
            assertEquals(listOf("a"), accounts.stored.map { it.id })
            assertEquals(DetailStatus.Ready, viewModel.uiState.value.status)
        }

    @Test
    fun `GIVEN the confirmation open WHEN dismissing THEN the account stays`() = runTest {
        givenAccount()
        val viewModel = viewModel()
        viewModel.requestDelete()

        viewModel.dismissDelete()

        assertFalse(viewModel.uiState.value.deleteConfirmVisible)
        assertEquals(1, accounts.stored.size)
    }

    @Test
    fun `GIVEN a transaction arrives after the confirmation opened WHEN confirming THEN the delete is blocked`() =
        runTest {
            givenAccount()
            val viewModel = viewModel()
            viewModel.requestDelete()
            transactions.upsert(testTransaction("t", "a"))

            viewModel.confirmDelete()

            assertEquals(listOf(AccountMessage.DeleteBlocked), messages)
            assertFalse(viewModel.uiState.value.closed)
            assertEquals(1, accounts.stored.size)
            assertFalse(viewModel.uiState.value.busy)
        }

    @Test
    fun `GIVEN a recurring series on the account WHEN confirming the delete THEN the delete is blocked`() = runTest {
        givenAccount()
        series.apply(
            SeriesWrite(
                series = TransactionSeries(
                    id = "s", kind = SeriesKind.MONTHLY, accountId = "a", categoryId = "c", amountCents = 1_000L,
                    startDate = TEST_TODAY, createdAt = TEST_NOW, updatedAt = TEST_NOW,
                ),
                at = TEST_NOW,
            ),
        )
        val viewModel = viewModel()
        viewModel.requestDelete()

        viewModel.confirmDelete()

        assertEquals(listOf(AccountMessage.DeleteBlocked), messages)
        assertEquals(1, accounts.stored.size)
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
            accounts = accounts,
            transactions = transactions,
            deleteAccount = DeleteAccountUseCase(accounts, transactions, series, clock),
            archiveAccount = ArchiveAccountUseCase(accounts, clock),
            adjustAccountBalance = AdjustAccountBalanceUseCase(accounts, transactions, clock, SequentialIdGenerator()),
            categories = FakeCategoryRepository(),
            series = series,
            settleEntry = SettleEntryUseCase(
                SetTransactionSettledUseCase(transactions, accounts, clock),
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
                    settledOn = TEST_TODAY,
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
    fun `GIVEN a marked installment of last month WHEN opening the detail THEN it leads in its own group and leaves the list`() =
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
        transactions.upsert(testTransaction("pending", "a", date = LocalDate(2026, 6, 10), settled = false))
    }

    @Test
    fun `GIVEN a paid entry WHEN marking it pending THEN it is pending and undo restores the exact payment`() = runTest {
        givenPaidAndPending()
        val viewModel = viewModel()

        viewModel.markEntryPending("paid")

        assertNull(transactions.get("paid")?.settledOn)
        assertEquals(listOf(AccountMessage.EntryPending), messenger.shown.map { it.message })
        messenger.shown.single().undo?.invoke()
        assertEquals(TEST_TODAY, transactions.get("paid")?.settledOn)
    }

    @Test
    fun `GIVEN a pending entry WHEN marking it pending THEN nothing is written or announced`() = runTest {
        givenPaidAndPending()
        val viewModel = viewModel()

        viewModel.markEntryPending("pending")

        assertNull(transactions.get("pending")?.settledOn)
        assertTrue(messenger.shown.isEmpty())
    }

    @Test
    fun `GIVEN an entry just paid WHEN a tap asks for pending at once THEN the payment stays`() = runTest {
        givenPaidAndPending()
        val viewModel = viewModel()

        viewModel.payEntry("pending")
        viewModel.markEntryPending("pending")

        assertEquals(TEST_TODAY, transactions.get("pending")?.settledOn)
        assertEquals(listOf(AccountMessage.EntryPaid), messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN an entry just marked pending WHEN a tap asks to pay at once THEN it stays pending`() = runTest {
        givenPaidAndPending()
        val viewModel = viewModel()

        viewModel.markEntryPending("paid")
        viewModel.payEntry("paid")

        assertNull(transactions.get("paid")?.settledOn)
        assertEquals(listOf(AccountMessage.EntryPending), messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN an installment paid ahead WHEN marking it pending THEN undo brings the payment back`() = runTest {
        givenPaidAndPending()
        transactions.upsert(testTransaction("ahead", "a", date = LocalDate(2026, 7, 10)).copy(settledOn = TEST_TODAY, seriesId = "s", installmentNumber = 2))
        val viewModel = viewModel()

        viewModel.markEntryPending("ahead")

        assertNull(transactions.get("ahead")?.settledOn)
        assertEquals(LocalDate(2026, 7, 10), transactions.get("ahead")?.date)
        messenger.shown.single().undo?.invoke()
        assertEquals(TEST_TODAY, transactions.get("ahead")?.settledOn)
    }

    @Test
    fun `GIVEN a balance adjustment WHEN marking it pending THEN it fails and stays settled`() = runTest {
        givenPaidAndPending()
        transactions.upsert(transactions.get("paid")!!.copy(id = "adjust", type = TransactionType.ADJUSTMENT))
        val viewModel = viewModel()

        viewModel.markEntryPending("adjust")

        assertEquals(TEST_TODAY, transactions.get("adjust")?.settledOn)
        assertEquals(listOf(AccountMessage.Failed), messenger.shown.map { it.message })
    }
}
