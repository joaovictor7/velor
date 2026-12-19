package app.velor.feature.accounts.presentation.ui.detail.viewmodel

import app.cash.turbine.test
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.usecase.AdjustAccountBalanceUseCase
import app.velor.core.domain.finance.usecase.DeleteAccountUseCase
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.accounts.AccountEditNavKey
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeInstitutionRepository
import app.velor.core.testing.finance.SequentialIdGenerator
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.accounts.analytic.screen.AccountDetailScreenAnalytic
import app.velor.feature.accounts.presentation.TEST_NOW
import app.velor.feature.accounts.presentation.TEST_TODAY
import app.velor.feature.accounts.presentation.testAccount
import app.velor.feature.accounts.presentation.testTransaction
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountDetailViewModelTest : BaseTest() {

    private val accounts = FakeFinancialAccountRepository()
    private val transactions = FakeFinancialTransactionRepository()
    private val institutions = FakeInstitutionRepository()
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)

    private fun viewModel(accountId: String = "a") = AccountDetailViewModel(
        accountId = accountId,
        analyticSender = analyticSender,
        observeLedger = ObserveLedgerUseCase(accounts, transactions, clock),
        institutionRepository = institutions,
        accounts = accounts,
        transactions = transactions,
        deleteAccount = DeleteAccountUseCase(accounts, transactions, clock),
        adjustAccountBalance = AdjustAccountBalanceUseCase(accounts, transactions, clock, SequentialIdGenerator()),
        clock = clock,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, AccountDetailScreenAnalytic),
    )

    private suspend fun givenAccount(balanceCents: Long = 10_000L) {
        accounts.upsert(testAccount("a", openingBalanceCents = balanceCents))
    }

    @Test
    fun `GIVEN a stored account WHEN created THEN the detail is ready with balance and no transactions`() = runTest {
        givenAccount()

        val state = viewModel().uiState.value

        assertEquals(DetailStatus.Ready, state.status)
        assertEquals(10_000L, state.account?.balanceCents)
        assertFalse(state.hasTransactions)
        assertNull(state.adjust)
    }

    @Test
    fun `GIVEN an unknown account WHEN created THEN the detail is not found`() = runTest {
        givenAccount()

        assertEquals(DetailStatus.NotFound, viewModel("missing").uiState.value.status)
    }

    @Test
    fun `GIVEN the current balance WHEN opening the adjustment THEN it starts at the balance with no difference`() =
        runTest {
            givenAccount(balanceCents = -2_500L)
            val viewModel = viewModel()

            viewModel.openAdjust()

            val adjust = assertNotNull(viewModel.uiState.value.adjust)
            assertEquals(2_500L, adjust.magnitudeCents)
            assertTrue(adjust.negative)
            assertEquals(0L, adjust.differenceCents)
        }

    @Test
    fun `GIVEN the adjustment open WHEN typing a real balance THEN the difference follows the sign`() = runTest {
        givenAccount()
        val viewModel = viewModel()
        viewModel.openAdjust()

        viewModel.setAdjustAmount(15_000L, negative = false)
        assertEquals(5_000L, viewModel.uiState.value.adjust?.differenceCents)

        viewModel.setAdjustAmount(2_000L, negative = true)
        assertEquals(-12_000L, viewModel.uiState.value.adjust?.differenceCents)
    }

    @Test
    fun `GIVEN a difference WHEN confirming THEN the adjustment is saved and announced with undo`() = runTest {
        givenAccount()
        val viewModel = viewModel()
        viewModel.openAdjust()
        viewModel.setAdjustAmount(15_000L, negative = false)

        viewModel.uiEvent.test {
            viewModel.confirmAdjust()
            val event = assertIs<AccountDetailUiEvent.ShowMessage>(awaitItem())
            assertEquals(DetailMessage.BalanceAdjusted, event.message)

            val adjustment = transactions.stored.single()
            assertEquals(TransactionType.ADJUSTMENT, adjustment.type)
            assertEquals(5_000L, adjustment.amountCents)
            assertNull(viewModel.uiState.value.adjust)
            assertEquals(15_000L, viewModel.uiState.value.account?.balanceCents)

            event.undo?.invoke()
            assertTrue(transactions.stored.isEmpty())
            assertEquals(10_000L, viewModel.uiState.value.account?.balanceCents)
        }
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
        viewModel.setAdjustAmount(1L, negative = false)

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
            viewModel.setAdjustAmount(15_000L, negative = false)
            transactions.failure = IllegalStateException("disk")

            viewModel.uiEvent.test {
                viewModel.confirmAdjust()
                assertEquals(DetailMessage.Failed, assertIs<AccountDetailUiEvent.ShowMessage>(awaitItem()).message)
            }

            val adjust = assertNotNull(viewModel.uiState.value.adjust)
            assertFalse(adjust.saving)
            assertEquals(15_000L, adjust.magnitudeCents)
        }

    @Test
    fun `GIVEN an active account WHEN toggling the archive THEN it is archived and then brought back`() = runTest {
        givenAccount()
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            viewModel.toggleArchive()
            assertEquals(DetailMessage.Archived, assertIs<AccountDetailUiEvent.ShowMessage>(awaitItem()).message)
            assertTrue(viewModel.uiState.value.account!!.archived)
            assertFalse(viewModel.uiState.value.busy)

            viewModel.toggleArchive()
            assertEquals(DetailMessage.Unarchived, assertIs<AccountDetailUiEvent.ShowMessage>(awaitItem()).message)
            assertFalse(viewModel.uiState.value.account!!.archived)
        }
    }

    @Test
    fun `GIVEN the write fails WHEN archiving THEN it reports the failure and is not left busy`() = runTest {
        givenAccount()
        val viewModel = viewModel()
        accounts.failure = IllegalStateException("disk")

        viewModel.uiEvent.test {
            viewModel.toggleArchive()
            assertEquals(DetailMessage.Failed, assertIs<AccountDetailUiEvent.ShowMessage>(awaitItem()).message)
        }
        assertFalse(viewModel.uiState.value.busy)
        assertFalse(viewModel.uiState.value.account!!.archived)
    }

    @Test
    fun `GIVEN an account with transactions WHEN asking to delete THEN the confirmation never opens`() = runTest {
        givenAccount()
        transactions.upsert(testTransaction("t", "a"))
        val viewModel = viewModel()

        viewModel.requestDelete()

        assertTrue(viewModel.uiState.value.hasTransactions)
        assertFalse(viewModel.uiState.value.deleteConfirmVisible)
    }

    @Test
    fun `GIVEN an account without transactions WHEN confirming the delete THEN it is deleted and Desfazer restores it`() =
        runTest {
            givenAccount()
            val viewModel = viewModel()

            viewModel.requestDelete()
            assertTrue(viewModel.uiState.value.deleteConfirmVisible)
            viewModel.uiEvent.test {
                viewModel.confirmDelete()
                val message = assertIs<AccountDetailUiEvent.ShowMessage>(awaitItem())
                assertEquals(DetailMessage.Deleted, message.message)
                assertEquals(AccountDetailUiEvent.Close, awaitItem())

                assertTrue(accounts.stored.isEmpty())
                assertFalse(viewModel.uiState.value.deleteConfirmVisible)
                assertFalse(viewModel.uiState.value.busy)

                message.undo?.invoke()
                assertEquals(listOf("a"), accounts.stored.map { it.id })
                assertEquals(DetailStatus.Ready, viewModel.uiState.value.status)
            }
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

            viewModel.uiEvent.test {
                viewModel.confirmDelete()
                assertEquals(DetailMessage.DeleteBlocked, assertIs<AccountDetailUiEvent.ShowMessage>(awaitItem()).message)
                expectNoEvents()
            }
            assertEquals(1, accounts.stored.size)
            assertFalse(viewModel.uiState.value.busy)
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
}
