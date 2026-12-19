package app.velor.feature.accounts.presentation.ui.accounts.viewmodel

import app.cash.turbine.test
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.InstitutionCatalog
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.accounts.AccountDetailNavKey
import app.velor.core.router.navkey.accounts.AccountEditNavKey
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeInstitutionRepository
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.accounts.analytic.screen.AccountsScreenAnalytic
import app.velor.feature.accounts.presentation.ITAU
import app.velor.feature.accounts.presentation.TEST_NOW
import app.velor.feature.accounts.presentation.TEST_TODAY
import app.velor.feature.accounts.presentation.testAccount
import app.velor.feature.accounts.presentation.testTransaction
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountsViewModelTest : BaseTest() {

    private class FlakyInstitutions(private val delegate: InstitutionRepository) : InstitutionRepository {
        var failing = true

        override fun observeCatalog(): Flow<InstitutionCatalog> = flow {
            if (failing) error("catalog failed")
            emitAll(delegate.observeCatalog())
        }
    }

    private val accounts = FakeFinancialAccountRepository()
    private val transactions = FakeFinancialTransactionRepository()
    private val institutions = FakeInstitutionRepository()
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val dispatcher = UnconfinedTestDispatcher()

    private fun viewModel(
        repository: InstitutionRepository = institutions,
        accountRepository: FinancialAccountRepository = accounts,
    ) = AccountsViewModel(
        analyticSender = analyticSender,
        observeLedger = ObserveLedgerUseCase(
            accounts = accountRepository,
            transactions = transactions,
            clock = clock,
            dispatcher = dispatcher,
        ),
        institutionRepository = repository,
        computation = dispatcher,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, AccountsScreenAnalytic),
    )

    @Test
    fun `GIVEN no accounts WHEN created THEN the list is ready and empty`() {
        val state = viewModel().uiState.value

        assertEquals(AccountsStatus.Ready, state.status)
        assertTrue(state.isEmpty)
        assertEquals(0L, state.totalBalanceCents)
    }

    @Test
    fun `GIVEN accounts of every kind WHEN created THEN the total only sums active accounts inside the total`() =
        runTest {
            accounts.upsert(testAccount("normal", name = "Nubank", openingBalanceCents = 100_000L))
            accounts.upsert(testAccount("negative", name = "Cartao", openingBalanceCents = -30_000L))
            accounts.upsert(
                testAccount("outside", name = "Cofre", openingBalanceCents = 500_000L, includeInTotal = false),
            )
            accounts.upsert(testAccount("old", name = "Antiga", openingBalanceCents = 90_000L, archived = true))

            val state = viewModel().uiState.value

            assertEquals(70_000L, state.totalBalanceCents)
            assertEquals(listOf("Cartao", "Cofre", "Nubank"), state.active.map { it.name })
            assertEquals(listOf("Antiga"), state.archived.map { it.name })
            assertEquals(90_000L, state.archived.single().balanceCents)
        }

    @Test
    fun `GIVEN pending transactions WHEN created THEN the forecast includes them up to the end of the month`() =
        runTest {
            accounts.upsert(testAccount("a", openingBalanceCents = 10_000L))
            transactions.upsert(testTransaction("t1", "a", amountCents = -2_000L, settled = false))
            transactions.upsert(
                testTransaction("t2", "a", amountCents = -9_000L, date = LocalDate(2026, 7, 1), settled = false),
            )

            val state = viewModel().uiState.value

            assertEquals(10_000L, state.totalBalanceCents)
            assertEquals(8_000L, state.totalForecastCents)
            assertEquals(LocalDate(2026, 6, 30), state.forecastDate)
        }

    @Test
    fun `GIVEN an account with an institution WHEN the catalog is available THEN the logo comes from it`() = runTest {
        accounts.upsert(testAccount("a", institutionIspb = ITAU.ispb))
        institutions.catalog.value = InstitutionCatalog.Available(listOf(ITAU))

        val item = viewModel().uiState.value.active.single()

        assertEquals(ITAU.logoUrl, item.logoUrl)
        assertEquals("Itaú", item.institutionName)
    }

    @Test
    fun `GIVEN an account with an institution WHEN the catalog is unavailable THEN it shows without logo`() = runTest {
        accounts.upsert(testAccount("a", institutionIspb = ITAU.ispb))

        val item = viewModel().uiState.value.active.single()

        assertNull(item.logoUrl)
        assertNull(item.institutionName)
    }

    @Test
    fun `GIVEN a list showing WHEN an account is created THEN the list renews by itself`() = runTest {
        val viewModel = viewModel()

        accounts.upsert(testAccount("a", openingBalanceCents = 500L))

        assertEquals(1, viewModel.uiState.value.active.size)
        assertEquals(500L, viewModel.uiState.value.totalBalanceCents)
    }

    @Test
    fun `GIVEN the ledger fails to load WHEN retrying THEN the list goes back to loading and then ready`() = runTest {
        accounts.upsert(testAccount("a", openingBalanceCents = 100L))
        val flaky = object : FinancialAccountRepository by accounts {
            var fail = true

            override fun observeAll(): Flow<List<FinancialAccount>> =
                if (fail) flow { error("accounts failed") } else accounts.observeAll()
        }
        val viewModel = viewModel(accountRepository = flaky)
        assertEquals(AccountsStatus.Error, viewModel.uiState.value.status)

        flaky.fail = false
        viewModel.retry()

        assertEquals(AccountsStatus.Ready, viewModel.uiState.value.status)
        assertEquals(100L, viewModel.uiState.value.totalBalanceCents)
    }

    @Test
    fun `GIVEN the catalog fails WHEN the list loads THEN it still shows without logos`() = runTest {
        accounts.upsert(testAccount("a", openingBalanceCents = 100L, institutionIspb = ITAU.ispb))

        val state = viewModel(FlakyInstitutions(institutions)).uiState.value

        assertEquals(AccountsStatus.Ready, state.status)
        assertNull(state.active.single().logoUrl)
    }

    @Test
    fun `GIVEN a late catalog WHEN it arrives THEN the list already showing gets the logo`() = runTest {
        accounts.upsert(testAccount("a", institutionIspb = ITAU.ispb))
        val viewModel = viewModel()
        assertNull(viewModel.uiState.value.active.single().logoUrl)

        institutions.catalog.value = InstitutionCatalog.Available(listOf(ITAU))

        assertEquals(ITAU.logoUrl, viewModel.uiState.value.active.single().logoUrl)
    }

    @Test
    fun `GIVEN accounts with balances WHEN loading THEN each one carries its weight in the total`() = runTest {
        accounts.upsert(testAccount("big", openingBalanceCents = 75_000L))
        accounts.upsert(testAccount("small", openingBalanceCents = 25_000L))
        accounts.upsert(testAccount("outside", openingBalanceCents = 90_000L, includeInTotal = false))

        val byId = viewModel().uiState.value.active.associateBy { it.id }

        assertEquals(75, byId.getValue("big").share?.percent)
        assertEquals(25, byId.getValue("small").share?.percent)
        assertNull(byId.getValue("outside").share)
    }

    @Test
    fun `GIVEN a pending entry WHEN loading THEN the account and the total carry the change until month end`() =
        runTest {
            accounts.upsert(testAccount("a", openingBalanceCents = 10_000L))
            accounts.upsert(testAccount("b", openingBalanceCents = 5_000L))
            transactions.upsert(testTransaction("t", "a", amountCents = -2_000L, settled = false))

            val state = viewModel().uiState.value

            assertEquals(-2_000L, state.active.first { it.id == "a" }.forecastChangeCents)
            assertNull(state.active.first { it.id == "b" }.forecastChangeCents)
            assertEquals(-2_000L, state.totalForecastChangeCents)
        }

    @Test
    fun `GIVEN nothing scheduled WHEN loading THEN no account and no total shows a trend`() = runTest {
        accounts.upsert(testAccount("a", openingBalanceCents = 10_000L))

        val state = viewModel().uiState.value

        assertNull(state.active.single().forecastChangeCents)
        assertNull(state.totalForecastChangeCents)
    }

    @Test
    fun `GIVEN the list WHEN opening an account or creating one THEN navigates to detail or to the empty form`() =
        runTest {
            val viewModel = viewModel()

            viewModel.uiEvent.test {
                viewModel.openAccount("a")
                assertEquals(AccountsUiEvent.NavigateTo(NavigationModel(AccountDetailNavKey("a"))), awaitItem())
                viewModel.newAccount()
                assertEquals(AccountsUiEvent.NavigateTo(NavigationModel(AccountEditNavKey())), awaitItem())
            }
        }
}
