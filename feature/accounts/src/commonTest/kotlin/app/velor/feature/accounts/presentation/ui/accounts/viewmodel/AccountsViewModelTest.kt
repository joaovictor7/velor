package app.velor.feature.accounts.presentation.ui.accounts.viewmodel

import app.cash.turbine.test
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.InstitutionCatalog
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.usecase.ArchiveAccountUseCase
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.accounts.AccountDetailNavKey
import app.velor.core.router.navkey.accounts.AccountEditNavKey
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeInstitutionRepository
import app.velor.core.testing.finance.FakeLedgerReadingRepository
import app.velor.core.testing.finance.FakePrincipalCurrencyRepository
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
import kotlin.test.assertFalse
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
    private val principal = FakePrincipalCurrencyRepository()
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val dispatcher = UnconfinedTestDispatcher()

    private fun viewModel(
        repository: InstitutionRepository = institutions,
        accountRepository: FinancialAccountRepository = accounts,
        unreadRecords: Int = 0,
        unsentAccountIds: Set<String> = emptySet(),
    ) = AccountsViewModel(
        analyticSender = analyticSender,
        observeLedger = ObserveLedgerUseCase(
            readings = FakeLedgerReadingRepository(accountRepository, transactions, unreadRecords)
                .also { it.unsentAccountIds.value = unsentAccountIds },
            clock = clock,
            dispatcher = dispatcher,
            principalCurrency = principal.observe(),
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
    fun `GIVEN rows that could not be read and no accounts WHEN created THEN the list is empty and the notice shows`() {
        val state = viewModel(unreadRecords = 2).uiState.value

        assertTrue(state.isEmpty)
        assertTrue(state.hasUnreadRecords)
    }

    @Test
    fun `GIVEN rows that could not be read and accounts WHEN created THEN the accounts and the notice show`() = runTest {
        accounts.upsert(testAccount("a", name = "Nubank", openingBalanceCents = 100_000L))

        val state = viewModel(unreadRecords = 1).uiState.value

        assertEquals(listOf("Nubank"), state.active.map { it.name })
        assertTrue(state.hasUnreadRecords)
    }

    @Test
    fun `GIVEN an account not sent yet WHEN created THEN only that item is flagged`() = runTest {
        accounts.upsert(testAccount("a", name = "Nubank"))
        accounts.upsert(testAccount("b", name = "Inter"))

        val state = viewModel(unsentAccountIds = setOf("b")).uiState.value

        assertEquals(listOf("Inter"), state.active.filter { it.unsent }.map { it.name })
    }

    @Test
    fun `GIVEN every row readable WHEN created THEN there is no notice`() {
        assertFalse(viewModel().uiState.value.hasUnreadRecords)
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

    @Test
    fun `GIVEN accounts in two currencies WHEN created THEN the principal comes first and each other has a group`() =
        runTest {
            accounts.upsert(testAccount("brl", name = "Nubank", openingBalanceCents = 100_000L))
            accounts.upsert(testAccount("eur", name = "N26", currency = "EUR", openingBalanceCents = 30_000L))
            accounts.upsert(testAccount("usd1", name = "Wise", currency = "USD", openingBalanceCents = 120_050L))
            accounts.upsert(testAccount("usd2", name = "Nomad", currency = "USD", openingBalanceCents = 86_000L))

            val state = viewModel().uiState.value

            assertEquals("BRL", state.principalCurrency)
            assertTrue(state.hasPrincipalAccounts)
            assertEquals(listOf("Nubank"), state.active.map { it.name })
            assertEquals(100_000L, state.totalBalanceCents)
            assertEquals(listOf("EUR", "USD"), state.otherGroups.map { it.currency })
            assertEquals(listOf("Nomad", "Wise"), state.otherGroups.last().items.map { it.name })
            assertEquals(listOf("USD", "USD"), state.otherGroups.last().items.map { it.currency })
        }

    @Test
    fun `GIVEN a group WHEN it has one account or more THEN the total shows only with more than one`() = runTest {
        accounts.upsert(testAccount("eur", currency = "EUR", openingBalanceCents = 30_000L))
        accounts.upsert(testAccount("usd1", name = "A", currency = "USD", openingBalanceCents = 120_050L))
        accounts.upsert(testAccount("usd2", name = "B", currency = "USD", openingBalanceCents = 86_000L))

        val groups = viewModel().uiState.value.otherGroups.associateBy { it.currency }

        assertFalse(groups.getValue("EUR").showTotal)
        assertTrue(groups.getValue("USD").showTotal)
        assertEquals(206_050L, groups.getValue("USD").totalBalanceCents)
    }

    @Test
    fun `GIVEN a group with accounts outside the total WHEN created THEN there is no group total`() = runTest {
        accounts.upsert(
            testAccount("usd1", name = "A", currency = "USD", openingBalanceCents = 100L).copy(includeInTotal = false),
        )
        accounts.upsert(
            testAccount("usd2", name = "B", currency = "USD", openingBalanceCents = 200L).copy(includeInTotal = false),
        )

        val group = viewModel().uiState.value.otherGroups.single()

        assertFalse(group.showTotal)
    }

    @Test
    fun `GIVEN the principal currency with only archived accounts WHEN created THEN there is no principal total`() =
        runTest {
            accounts.upsert(testAccount("brl", name = "Old", openingBalanceCents = 100L, archived = true))
            accounts.upsert(testAccount("usd", currency = "USD", openingBalanceCents = 120_050L))

            assertFalse(viewModel().uiState.value.hasPrincipalAccounts)
        }

    @Test
    fun `GIVEN no account in the principal currency WHEN created THEN there is no principal total`() = runTest {
        accounts.upsert(testAccount("usd", currency = "USD", openingBalanceCents = 120_050L))

        val state = viewModel().uiState.value

        assertFalse(state.hasPrincipalAccounts)
        assertTrue(state.active.isEmpty())
        assertFalse(state.isEmpty)
        assertEquals(listOf("USD"), state.otherGroups.map { it.currency })
    }

    @Test
    fun `GIVEN accounts in two currencies WHEN weighing THEN each weighs inside its own currency`() = runTest {
        accounts.upsert(testAccount("brl", currency = "BRL", openingBalanceCents = 100_000L))
        accounts.upsert(testAccount("usd", currency = "USD", openingBalanceCents = 5_000L))

        val state = viewModel().uiState.value

        assertEquals(100, state.active.single().share?.percent)
        assertEquals(100, state.otherGroups.single().items.single().share?.percent)
    }

    @Test
    fun `GIVEN an archived account in another currency WHEN created THEN it stays archived with its currency`() =
        runTest {
            accounts.upsert(testAccount("brl", openingBalanceCents = 100_000L))
            accounts.upsert(testAccount("usd", currency = "USD", openingBalanceCents = 5_000L, archived = true))

            val state = viewModel().uiState.value

            assertTrue(state.otherGroups.isEmpty())
            assertEquals(listOf("USD"), state.archived.map { it.currency })
        }

    @Test
    fun `GIVEN the principal currency changes WHEN observing THEN the groups are rebuilt without changing accounts`() =
        runTest {
            accounts.upsert(testAccount("brl", openingBalanceCents = 100_000L))
            accounts.upsert(testAccount("usd", currency = "USD", openingBalanceCents = 5_000L))
            val viewModel = viewModel()

            principal.set("USD")

            val state = viewModel.uiState.value
            assertEquals("USD", state.principalCurrency)
            assertEquals(listOf("usd"), state.active.map { it.id })
            assertEquals(5_000L, state.totalBalanceCents)
            assertEquals(listOf("BRL"), state.otherGroups.map { it.currency })
        }

    @Test
    fun `GIVEN an active account and an archived one WHEN created THEN the archived section is closed`() = runTest {
        accounts.upsert(testAccount("brl"))
        accounts.upsert(testAccount("old", archived = true))

        assertFalse(viewModel().uiState.value.archivedExpanded)
    }

    @Test
    fun `GIVEN only another currency active and an archived account WHEN created THEN the section is closed`() =
        runTest {
            accounts.upsert(testAccount("usd", currency = "USD"))
            accounts.upsert(testAccount("old", archived = true))

            val state = viewModel().uiState.value

            assertTrue(state.active.isEmpty())
            assertFalse(state.archivedExpanded)
        }

    @Test
    fun `GIVEN only archived accounts WHEN created THEN the archived section is open`() = runTest {
        accounts.upsert(testAccount("old", archived = true))

        assertTrue(viewModel().uiState.value.archivedExpanded)
    }

    @Test
    fun `GIVEN the user chose to open the section WHEN the data renews THEN the choice stays`() = runTest {
        accounts.upsert(testAccount("brl"))
        accounts.upsert(testAccount("old", archived = true))
        val viewModel = viewModel()

        viewModel.setArchivedExpanded(true)
        accounts.upsert(testAccount("other"))

        assertEquals(2, viewModel.uiState.value.active.size)
        assertTrue(viewModel.uiState.value.archivedExpanded)
    }

    @Test
    fun `GIVEN the user chose to close the section WHEN the data renews and retrying THEN the choice stays`() =
        runTest {
            accounts.upsert(testAccount("old", archived = true))
            val viewModel = viewModel()

            viewModel.setArchivedExpanded(false)
            accounts.upsert(testAccount("older", archived = true))
            assertFalse(viewModel.uiState.value.archivedExpanded)

            viewModel.retry()

            assertEquals(AccountsStatus.Ready, viewModel.uiState.value.status)
            assertEquals(2, viewModel.uiState.value.archived.size)
            assertFalse(viewModel.uiState.value.archivedExpanded)
        }

    @Test
    fun `GIVEN no active account WHEN an archived one is opened and unarchived THEN the section stays open`() =
        runTest {
            accounts.upsert(testAccount("old", archived = true))
            accounts.upsert(testAccount("older", archived = true))
            val viewModel = viewModel()

            viewModel.openAccount("old")
            accounts.upsert(testAccount("old"))

            assertEquals(listOf("old"), viewModel.uiState.value.active.map { it.id })
            assertTrue(viewModel.uiState.value.archivedExpanded)
        }

    @Test
    fun `GIVEN an account that is not archived WHEN opened THEN the section keeps following the default`() = runTest {
        accounts.upsert(testAccount("brl"))
        accounts.upsert(testAccount("old", archived = true))
        val viewModel = viewModel()

        viewModel.openAccount("brl")
        accounts.upsert(testAccount("brl", archived = true))

        assertNull(viewModel.uiState.value.archivedExpandedChoice)
        assertTrue(viewModel.uiState.value.archivedExpanded)
    }

    @Test
    fun `GIVEN an archived account WHEN the archive is undone THEN it returns to its place and the totals follow`() =
        runTest {
            accounts.upsert(testAccount("a", name = "Alfa", openingBalanceCents = 1_000L))
            accounts.upsert(testAccount("b", name = "Beta", openingBalanceCents = 2_000L))
            accounts.upsert(testAccount("c", name = "Gama", openingBalanceCents = 4_000L))
            val viewModel = viewModel()

            val outcome = ArchiveAccountUseCase(accounts, clock)("b") as ArchiveAccountUseCase.Outcome.Archived

            assertEquals(listOf("Alfa", "Gama"), viewModel.uiState.value.active.map { it.name })
            assertEquals(listOf("Beta"), viewModel.uiState.value.archived.map { it.name })
            assertEquals(5_000L, viewModel.uiState.value.totalBalanceCents)

            outcome.undo()

            val state = viewModel.uiState.value
            assertEquals(listOf("Alfa", "Beta", "Gama"), state.active.map { it.name })
            assertTrue(state.archived.isEmpty())
            assertEquals(7_000L, state.totalBalanceCents)
            assertEquals(7_000L, state.totalForecastCents)
        }

    @Test
    fun `GIVEN a deleted archived account WHEN the delete is undone THEN it goes back to the archived ones`() =
        runTest {
            accounts.upsert(testAccount("a", name = "Alfa", openingBalanceCents = 1_000L))
            accounts.upsert(testAccount("old", name = "Antiga", openingBalanceCents = 2_000L, archived = true))
            val viewModel = viewModel()

            accounts.delete("old", clock.now())
            assertTrue(viewModel.uiState.value.archived.isEmpty())

            accounts.restore("old", clock.now())

            val state = viewModel.uiState.value
            assertEquals(listOf("Antiga"), state.archived.map { it.name })
            assertEquals(listOf("Alfa"), state.active.map { it.name })
            assertEquals(1_000L, state.totalBalanceCents)
        }
}
