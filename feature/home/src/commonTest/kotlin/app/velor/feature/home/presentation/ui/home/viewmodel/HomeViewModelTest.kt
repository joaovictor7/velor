package app.velor.feature.home.presentation.ui.home.viewmodel

import app.cash.turbine.test
import kotlinx.coroutines.flow.emptyFlow
import app.velor.feature.home.presentation.FakeAlertPreferencesRepository
import app.velor.core.router.navkey.home.NotificationsNavKey
import app.velor.core.domain.finance.repository.AlertPreferencesRepository
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.designsystem.component.ledger.LedgerEntryStatus
import app.velor.core.designsystem.component.pace.enums.Pace
import app.velor.core.domain.enums.Theme
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.Institution
import app.velor.core.domain.finance.model.InstitutionCatalog
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.repository.InstitutionRepository
import app.velor.core.domain.finance.rule.CurrencyAmount
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.domain.finance.usecase.OverduePayment
import app.velor.core.domain.finance.usecase.SetTransactionSettledUseCase
import app.velor.core.domain.finance.usecase.SettleEntryUseCase
import app.velor.core.domain.finance.usecase.UndoSaveTransactionUseCase
import app.velor.core.domain.repository.AppPreferencesRepository
import app.velor.core.router.enums.RootTabSlot
import app.velor.core.router.model.NavigationModel
import app.velor.core.router.navkey.accounts.AccountDetailNavKey
import app.velor.core.router.navkey.accounts.AccountEditNavKey
import app.velor.core.router.navkey.insights.InsightsNavKey
import app.velor.core.router.navkey.settings.SettingsNavKey
import app.velor.core.router.navkey.transactions.LedgerFilter
import app.velor.core.router.navkey.transactions.LedgerNavKey
import app.velor.core.router.navkey.transactions.TransactionDetailNavKey
import app.velor.core.router.navkey.transactions.TransactionEditNavKey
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
import app.velor.feature.home.analytic.screen.HomeScreenAnalytic
import app.velor.feature.home.presentation.TEST_NOW
import app.velor.feature.home.presentation.TEST_TODAY
import app.velor.feature.home.presentation.message.HomeMessage
import app.velor.feature.home.presentation.testAccount
import app.velor.feature.home.presentation.testTransaction
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.Month
import kotlinx.datetime.YearMonth

class HomeViewModelTest : BaseTest() {

    private class RecordingPreferences : AppPreferencesRepository {
        val hidden = MutableStateFlow(false)
        override val theme: Flow<Theme> = MutableStateFlow(Theme.AUTO)
        override val hideValues: Flow<Boolean> = hidden

        override suspend fun setTheme(theme: Theme) = Unit

        override suspend fun setHideValues(hidden: Boolean) {
            this.hidden.value = hidden
        }
    }

    private class FlakyAccounts(private val delegate: FakeFinancialAccountRepository) :
        FinancialAccountRepository by delegate {
        var fail = true

        override fun observeAll(): Flow<List<FinancialAccount>> =
            if (fail) flow { error("disk") } else delegate.observeAll()
    }

    private val accounts = FakeFinancialAccountRepository()
    private val transactions = FakeFinancialTransactionRepository()
    private val series = FakeTransactionSeriesRepository()
    private val preferences = RecordingPreferences()
    private val messenger = RecordingMessenger<HomeMessage>()
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val dispatcher = UnconfinedTestDispatcher()

    private fun viewModel(
        accountRepository: FinancialAccountRepository = accounts,
        institutions: InstitutionRepository = FakeInstitutionRepository(),
        principal: Flow<String> = flowOf("BRL"),
        resumeSync: Flow<Boolean> = flowOf(false),
        alertsSupported: Boolean = false,
        unreadAlerts: Flow<Int> = emptyFlow(),
        alertPreferences: AlertPreferencesRepository? = null,
    ) = HomeViewModel(
        analyticSender = analyticSender,
        observeLedger = ObserveLedgerUseCase(
            FakeLedgerReadingRepository(accountRepository, transactions),
            clock,
            dispatcher,
            principalCurrency = principal,
            resumeSync = resumeSync,
        ),
        institutionRepository = institutions,
        categories = FakeCategoryRepository(),
        series = series,
        appPreferences = preferences,
        settleEntry = SettleEntryUseCase(
            SetTransactionSettledUseCase(transactions, accountRepository, series, clock),
            UndoSaveTransactionUseCase(transactions, clock),
            clock,
        ),
        ids = SequentialIdGenerator(),
        messenger = messenger,
        computation = dispatcher,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, HomeScreenAnalytic),
        alertsSupported = alertsSupported,
        unreadAlerts = unreadAlerts,
        alertPreferences = alertPreferences,
    )

    private suspend fun givenAccount(balanceCents: Long = 100_000L) {
        accounts.upsert(testAccount("a", openingBalanceCents = balanceCents))
    }

    @Test
    fun `GIVEN the entry animation was shown WHEN data changes THEN it does not animate again`() = runTest {
        givenAccount()
        val viewModel = viewModel()
        assertTrue(viewModel.uiState.value.animateEntry)

        viewModel.entryAnimationShown()
        givenAccount(balanceCents = 200_000L)

        assertEquals(200_000L, viewModel.uiState.value.balanceCents)
        assertFalse(viewModel.uiState.value.animateEntry)
    }

    @Test
    fun `GIVEN no accounts WHEN created THEN it is ready without accounts`() {
        val state = viewModel().uiState.value

        assertEquals(HomeStatus.Ready, state.status)
        assertFalse(state.hasAccounts)
        assertTrue(state.recent.isEmpty())
    }

    @Test
    fun `GIVEN only archived accounts WHEN created THEN it counts as no accounts`() = runTest {
        accounts.upsert(testAccount("old", archived = true))

        assertFalse(viewModel().uiState.value.hasAccounts)
    }

    @Test
    fun `GIVEN an account without entries WHEN created THEN the balance is the opening one and the month is empty`() =
        runTest {
            givenAccount(50_000L)

            val state = viewModel().uiState.value

            assertTrue(state.hasAccounts)
            assertEquals(50_000L, state.balanceCents)
            assertEquals(0L, state.incomeCents)
            assertEquals(0L, state.expenseCents)
            assertEquals(0, state.toResolveCount)
            assertTrue(state.recent.isEmpty())
            assertEquals(TEST_TODAY, state.today)
        }

    @Test
    fun `GIVEN confirmed and pending entries WHEN created THEN the totals follow the ledger rules`() = runTest {
        givenAccount(100_000L)
        accounts.upsert(testAccount("off", openingBalanceCents = 900_000L, includeInTotal = false))
        transactions.upsert(testTransaction("spent", amountCents = -20_000L))
        transactions.upsert(testTransaction("earned", amountCents = 50_000L))
        transactions.upsert(testTransaction("outOfCalc", amountCents = -7_000L, excludedFromTotals = true))
        transactions.upsert(testTransaction("outside", accountId = "off", amountCents = -3_000L))
        transactions.upsert(
            testTransaction("later", amountCents = -10_000L, date = LocalDate(2026, 6, 20), settled = false),
        )

        val state = viewModel().uiState.value

        assertEquals(100_000L - 20_000L + 50_000L - 7_000L, state.balanceCents)
        assertEquals(50_000L, state.incomeCents)
        assertEquals(20_000L, state.expenseCents)
        assertEquals(50_000L - 20_000L - 10_000L, state.forecastResultCents)
        assertEquals(16, state.daysLeft)
        assertEquals(1_250L, state.freePerDayCents)
    }

    @Test
    fun `GIVEN expected expenses above income WHEN created THEN the free per day is zero and overspent`() = runTest {
        givenAccount()
        transactions.upsert(
            testTransaction("big", amountCents = -9_000L, date = LocalDate(2026, 6, 25), settled = false),
        )

        val state = viewModel().uiState.value

        assertEquals(0L, state.freePerDayCents)
    }

    @Test
    fun `GIVEN a negative total WHEN created THEN the balance keeps its sign`() = runTest {
        givenAccount(-25_000L)

        assertEquals(-25_000L, viewModel().uiState.value.balanceCents)
    }

    @Test
    fun `GIVEN many pending entries WHEN created THEN three are listed oldest first with the due kind and all are counted`() =
        runTest {
            givenAccount()
            transactions.upsert(testTransaction("overdue", date = LocalDate(2026, 5, 30), settled = false))
            transactions.upsert(testTransaction("today", date = TEST_TODAY, settled = false))
            transactions.upsert(testTransaction("soon", date = LocalDate(2026, 6, 18), settled = false))
            transactions.upsert(testTransaction("end", date = LocalDate(2026, 6, 28), settled = false))
            transactions.upsert(testTransaction("nextMonth", date = LocalDate(2026, 7, 2), settled = false))

            val state = viewModel().uiState.value

            assertEquals(4, state.toResolveCount)
            assertEquals(listOf("overdue", "today", "soon"), state.toResolve.map { it.entry.id })
            assertEquals(listOf(DueKind.Overdue, DueKind.Today, DueKind.Upcoming), state.toResolve.map { it.due })
            assertEquals(setOf(15, 18, 28), state.dueDays)
        }

    @Test
    fun `GIVEN spending on some days WHEN created THEN the ruler levels are shares of the highest day`() = runTest {
        givenAccount()
        transactions.upsert(testTransaction("t1", amountCents = -4_000L, date = LocalDate(2026, 6, 2)))
        transactions.upsert(testTransaction("t2", amountCents = -2_000L, date = LocalDate(2026, 6, 3)))

        val levels = viewModel().uiState.value.rulerLevels

        assertEquals(30, levels.size)
        assertEquals(1f, levels[1])
        assertEquals(0.5f, levels[2])
        assertEquals(0f, levels[0])
    }

    @Test
    fun `GIVEN more than five entries WHEN created THEN the latest five are listed newest first`() = runTest {
        givenAccount()
        (1..7).forEach { transactions.upsert(testTransaction("t$it", date = LocalDate(2026, 6, it))) }

        assertEquals(listOf("t7", "t6", "t5", "t4", "t3"), viewModel().uiState.value.recent.map { it.id })
    }

    @Test
    fun `GIVEN archived and outside accounts WHEN created THEN the archived one is hidden and the other is flagged`() =
        runTest {
            givenAccount()
            accounts.upsert(testAccount("old", archived = true))
            accounts.upsert(testAccount("reserve", name = "Reserva", includeInTotal = false))

            val state = viewModel().uiState.value

            assertEquals(listOf("Conta a", "Reserva"), state.accounts.map { it.name })
            assertFalse(state.accounts.last().includeInTotal)
        }

    @Test
    fun `GIVEN a pending expense WHEN paying THEN it is settled and the message undoes it`() = runTest {
        givenAccount()
        transactions.upsert(testTransaction("bill", date = TEST_TODAY, settled = false))
        val viewModel = viewModel()

        viewModel.payEntry("bill")

        assertTrue(transactions.get("bill")!!.settled)
        assertEquals(listOf(HomeMessage.Paid), messenger.shown.map { it.message })
        messenger.shown.single().undo?.invoke()
        assertFalse(transactions.get("bill")!!.settled)
        assertEquals(listOf("bill"), viewModel.uiState.value.toResolve.map { it.entry.id })
    }

    @Test
    fun `GIVEN a pending income WHEN paying THEN the message says received`() = runTest {
        givenAccount()
        transactions.upsert(testTransaction("salary", amountCents = 300_000L, date = TEST_TODAY, settled = false))

        viewModel().payEntry("salary")

        assertEquals(listOf(HomeMessage.Received), messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN the hide choice WHEN toggling THEN the shared preference is written`() = runTest {
        val viewModel = viewModel()

        viewModel.setHideValues(true)
        assertTrue(preferences.hidden.value)
        viewModel.setHideValues(false)
        assertFalse(preferences.hidden.value)
    }

    @Test
    fun `GIVEN the screen WHEN opening destinations THEN the right keys are navigated`() = runTest {
        givenAccount()
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            viewModel.openSettings()
            assertEquals(NavigationModel(SettingsNavKey), (awaitItem() as HomeUiEvent.NavigateTo).navigationModel)
            viewModel.openDay(9)
            assertEquals(
                NavigationModel(LedgerNavKey(day = LocalDate(2026, 6, 9))),
                (awaitItem() as HomeUiEvent.NavigateTo).navigationModel,
            )
            viewModel.openToResolve()
            assertEquals(
                NavigationModel(LedgerNavKey(filter = LedgerFilter.TO_RESOLVE)),
                (awaitItem() as HomeUiEvent.NavigateTo).navigationModel,
            )
            viewModel.openLedger()
            assertEquals(NavigationModel(LedgerNavKey()), (awaitItem() as HomeUiEvent.NavigateTo).navigationModel)
            viewModel.openEntry("x")
            assertEquals(
                NavigationModel(TransactionDetailNavKey("x")),
                (awaitItem() as HomeUiEvent.NavigateTo).navigationModel,
            )
            viewModel.openAccount("a")
            assertEquals(
                NavigationModel(AccountDetailNavKey("a")),
                (awaitItem() as HomeUiEvent.NavigateTo).navigationModel,
            )
            viewModel.newAccount()
            assertEquals(NavigationModel(AccountEditNavKey()), (awaitItem() as HomeUiEvent.NavigateTo).navigationModel)
            viewModel.launch()
            val key = (awaitItem() as HomeUiEvent.NavigateTo).navigationModel.navKey
            assertNotNull((key as TransactionEditNavKey).entryId)
        }
    }

    @Test
    fun `GIVEN the data fails to load WHEN retrying THEN it shows the error and then recovers`() = runTest {
        givenAccount()
        val flaky = FlakyAccounts(accounts)
        val viewModel = viewModel(flaky)
        assertEquals(HomeStatus.Error, viewModel.uiState.value.status)

        flaky.fail = false
        viewModel.retry()

        assertEquals(HomeStatus.Ready, viewModel.uiState.value.status)
        assertTrue(viewModel.uiState.value.hasAccounts)
    }

    @Test
    fun `GIVEN the day changes WHEN the clock moves THEN the screen renews for the new day`() = runTest {
        givenAccount()
        transactions.upsert(testTransaction("bill", date = LocalDate(2026, 6, 16), settled = false))
        val viewModel = viewModel()
        assertEquals(DueKind.Upcoming, viewModel.uiState.value.toResolve.single().due)

        clock.today = LocalDate(2026, 6, 16)

        assertEquals(LocalDate(2026, 6, 16), viewModel.uiState.value.today)
        assertEquals(DueKind.Today, viewModel.uiState.value.toResolve.single().due)
    }

    private suspend fun givenMarkedInstallment() {
        givenAccount()
        transactions.upsert(
            testTransaction(
                "marked",
                date = LocalDate(2026, 5, 20),
                settled = false,
                onNextStatement = true,
                seriesId = "s",
                installmentNumber = 1,
            ),
        )
    }

    @Test
    fun `GIVEN a marked installment in its statement month WHEN created THEN it reads as the statement and is not due today`() =
        runTest {
            givenMarkedInstallment()

            val state = viewModel().uiState.value

            val item = state.toResolve.single()
            assertEquals(DueKind.Statement, item.due)
            assertEquals(YearMonth(2026, Month.JUNE), item.statementMonth)
            assertEquals(LocalDate(2026, 5, 20), item.dueDate)
            assertEquals(0, state.todayCount)
            assertEquals(0, state.overdueCount)
            assertEquals(1, state.laterCount)
            assertEquals(1, state.toResolveCount)
            assertEquals(false, item.entry.dueToday)
        }

    @Test
    fun `GIVEN a marked installment WHEN the statement month reaches its last day THEN it is still not due today`() =
        runTest {
            givenMarkedInstallment()
            val viewModel = viewModel()

            clock.today = LocalDate(2026, 6, 30)

            val state = viewModel.uiState.value
            assertEquals(DueKind.Statement, state.toResolve.single().due)
            assertEquals(0, state.todayCount)
            assertEquals(0, state.overdueCount)
            assertEquals(false, state.toResolve.single().entry.dueToday)
        }

    @Test
    fun `GIVEN a marked installment WHEN the statement month ends THEN it becomes overdue`() = runTest {
        givenMarkedInstallment()
        val viewModel = viewModel()

        clock.today = LocalDate(2026, 7, 1)

        val state = viewModel.uiState.value
        assertEquals(DueKind.Overdue, state.toResolve.single().due)
        assertEquals(LocalDate(2026, 6, 30), state.toResolve.single().dueDate)
        assertEquals(1, state.overdueCount)
        assertEquals(0, state.todayCount)
    }

    @Test
    fun `GIVEN a marked installment WHEN the days pass THEN its entry is payable and overdue only after the statement month`() =
        runTest {
            givenMarkedInstallment()
            val viewModel = viewModel()
            assertEquals(LedgerEntryStatus.Pending, viewModel.uiState.value.toResolve.single().entry.status)
            assertTrue(viewModel.uiState.value.toResolve.single().entry.canPay)

            clock.today = LocalDate(2026, 6, 30)
            assertEquals(LedgerEntryStatus.Pending, viewModel.uiState.value.toResolve.single().entry.status)

            clock.today = LocalDate(2026, 7, 1)
            assertEquals(LedgerEntryStatus.Overdue, viewModel.uiState.value.toResolve.single().entry.status)
            assertTrue(viewModel.uiState.value.toResolve.single().entry.canPay)
        }

    @Test
    fun `GIVEN spending in two categories WHEN created THEN the biggest one is on top and opens the insights`() =
        runTest {
            givenAccount()
            transactions.upsert(testTransaction("small", amountCents = -2_000L))
            transactions.upsert(testTransaction("big", amountCents = -6_000L).copy(categoryId = "other"))
            val viewModel = viewModel()

            val top = viewModel.uiState.value.topCategory

            assertEquals(6_000L, top?.cents)
            assertEquals(75, top?.percent)
            viewModel.uiEvent.test {
                viewModel.openInsights()
                assertEquals(NavigationModel(InsightsNavKey), (awaitItem() as HomeUiEvent.NavigateTo).navigationModel)
            }
        }

    @Test
    fun `GIVEN no spending WHEN created THEN there is no biggest expense`() = runTest {
        givenAccount()

        assertNull(viewModel().uiState.value.topCategory)
    }

    private suspend fun givenMonth(incomeCents: Long, spentCents: Long) {
        givenAccount(0L)
        if (incomeCents > 0) transactions.upsert(testTransaction("in", amountCents = incomeCents))
        if (spentCents > 0) transactions.upsert(testTransaction("out", amountCents = -spentCents))
    }

    @Test
    fun `GIVEN a month without income or spending WHEN created THEN there is no pace`() = runTest {
        givenMonth(incomeCents = 0L, spentCents = 0L)

        assertNull(viewModel().uiState.value.pace)
    }

    @Test
    fun `GIVEN only pending entries that cancel out WHEN created THEN there is no pace`() = runTest {
        givenAccount(0L)
        val date = LocalDate(2026, 6, 20)
        transactions.upsert(testTransaction("in", amountCents = 10_000L, date = date, settled = false))
        transactions.upsert(testTransaction("out", amountCents = -10_000L, date = date, settled = false))

        val state = viewModel().uiState.value

        assertEquals(0L, state.freePerDayCents)
        assertNull(state.pace)
    }

    @Test
    fun `GIVEN nothing left to spend per day with movement WHEN created THEN the pace is tight`() = runTest {
        givenMonth(incomeCents = 20_000L, spentCents = 20_000L)

        val state = viewModel().uiState.value

        assertEquals(0L, state.freePerDayCents)
        assertEquals(Pace.Tight, state.pace)
    }

    @Test
    fun `GIVEN free per day above the average spend WHEN created THEN the pace is calm`() = runTest {
        givenMonth(incomeCents = 50_000L, spentCents = 20_000L)

        assertEquals(Pace.Calm, viewModel().uiState.value.pace)
    }

    @Test
    fun `GIVEN free per day from half of the average spend WHEN created THEN the pace asks for attention`() = runTest {
        givenMonth(incomeCents = 40_000L, spentCents = 20_000L)

        assertEquals(Pace.Attention, viewModel().uiState.value.pace)
    }

    @Test
    fun `GIVEN free per day below half of the average spend WHEN created THEN the pace is tight`() = runTest {
        givenMonth(incomeCents = 21_000L, spentCents = 20_000L)

        assertEquals(Pace.Tight, viewModel().uiState.value.pace)
    }

    @Test
    fun `GIVEN a month overspent by pending entries only WHEN created THEN the pace is tight`() = runTest {
        givenAccount()
        transactions.upsert(
            testTransaction("big", amountCents = -9_000L, date = LocalDate(2026, 6, 25), settled = false),
        )

        assertEquals(Pace.Tight, viewModel().uiState.value.pace)
    }

    @Test
    fun `GIVEN an overspent month with confirmed movement WHEN created THEN the pace is tight`() = runTest {
        givenMonth(incomeCents = 20_000L, spentCents = 5_000L)
        transactions.upsert(
            testTransaction("big", amountCents = -90_000L, date = LocalDate(2026, 6, 25), settled = false),
        )

        assertEquals(Pace.Tight, viewModel().uiState.value.pace)
    }

    @Test
    fun `GIVEN pending entries WHEN created THEN they are counted by urgency`() = runTest {
        givenAccount()
        transactions.upsert(testTransaction("overdue", date = LocalDate(2026, 5, 30), settled = false))
        transactions.upsert(testTransaction("overdue2", date = LocalDate(2026, 6, 1), settled = false))
        transactions.upsert(testTransaction("today", date = TEST_TODAY, settled = false))
        transactions.upsert(testTransaction("soon", date = LocalDate(2026, 6, 18), settled = false))
        transactions.upsert(testTransaction("nextMonth", date = LocalDate(2026, 7, 2), settled = false))

        val state = viewModel().uiState.value

        assertEquals(2, state.overdueCount)
        assertEquals(1, state.todayCount)
        assertEquals(1, state.laterCount)
    }

    @Test
    fun `GIVEN a catalog that never answers WHEN created THEN the screen is ready with no logo`() = runTest {
        accounts.upsert(testAccount("a").copy(institutionIspb = "60701190"))
        transactions.upsert(testTransaction("t1"))
        val silent = object : InstitutionRepository {
            override fun observeCatalog(): Flow<InstitutionCatalog> = flow { awaitCancellation() }
        }

        val state = viewModel(institutions = silent).uiState.value

        assertEquals(HomeStatus.Ready, state.status)
        assertNull(state.accounts.single().logoUrl)
        assertNull(state.recent.single().accountLogoUrl)
    }

    @Test
    fun `GIVEN a catalog that failed WHEN retrying THEN the logos are read again`() = runTest {
        accounts.upsert(testAccount("a").copy(institutionIspb = "60701190"))
        transactions.upsert(testTransaction("t1"))
        var failing = true
        val flaky = object : InstitutionRepository {
            override fun observeCatalog(): Flow<InstitutionCatalog> = if (failing) {
                flow { throw IllegalStateException() }
            } else {
                flowOf(
                    InstitutionCatalog.Available(
                        listOf(Institution("60701190", 341, "Itau", "Itau Unibanco", "https://logo/itau.png")),
                    ),
                )
            }
        }
        val viewModel = viewModel(institutions = flaky)
        assertNull(viewModel.uiState.value.recent.single().accountLogoUrl)

        failing = false
        viewModel.retry()

        assertEquals("https://logo/itau.png", viewModel.uiState.value.recent.single().accountLogoUrl)
    }

    @Test
    fun `GIVEN the catalog arrives later WHEN it has the logo THEN accounts and entries get it`() = runTest {
        accounts.upsert(testAccount("a").copy(institutionIspb = "60701190"))
        transactions.upsert(testTransaction("t1"))
        val institutions = FakeInstitutionRepository()
        val viewModel = viewModel(institutions = institutions)
        assertNull(viewModel.uiState.value.recent.single().accountLogoUrl)

        institutions.catalog.value = InstitutionCatalog.Available(
            listOf(Institution("60701190", 341, "Itau", "Itau Unibanco", "https://logo/itau.png")),
        )

        assertEquals("https://logo/itau.png", viewModel.uiState.value.recent.single().accountLogoUrl)
        assertEquals("https://logo/itau.png", viewModel.uiState.value.accounts.single().logoUrl)
    }

    @Test
    fun `GIVEN accounts in two currencies WHEN created THEN the totals use the main one and the other is listed apart`() =
        runTest {
            givenAccount(100_000L)
            accounts.upsert(testAccount("usd", openingBalanceCents = 30_000L, currency = "USD"))
            transactions.upsert(testTransaction("spentBrl", amountCents = -20_000L))
            transactions.upsert(testTransaction("spentUsd", accountId = "usd", amountCents = -5_000L))

            val state = viewModel().uiState.value

            assertEquals("BRL", state.currencyCode)
            assertEquals(80_000L, state.balanceCents)
            assertEquals(20_000L, state.expenseCents)
            assertEquals(listOf(CurrencyAmount(currency = "USD", cents = 25_000L)), state.otherCurrencies)
            assertFalse(state.noPrincipalAccounts)
        }

    @Test
    fun `GIVEN only BRL accounts WHEN created THEN there is nothing about other currencies`() = runTest {
        givenAccount(100_000L)
        transactions.upsert(testTransaction("pending", date = TEST_TODAY, settled = false))

        val state = viewModel().uiState.value

        assertTrue(state.otherCurrencies.isEmpty())
        assertEquals(listOf(CurrencyAmount(currency = "BRL", cents = -1_000L)), state.toResolveTotals)
        assertTrue(state.toResolve.all { it.entry.currencyCode == "BRL" })
        assertTrue(state.accounts.all { it.currencyCode == "BRL" })
    }

    @Test
    fun `GIVEN the main currency is changed with the screen open WHEN it emits THEN the state follows at once`() =
        runTest {
            givenAccount(100_000L)
            accounts.upsert(testAccount("usd", openingBalanceCents = 30_000L, currency = "USD"))
            val principal = MutableStateFlow("BRL")
            val viewModel = viewModel(principal = principal)

            assertEquals(100_000L, viewModel.uiState.value.balanceCents)

            principal.value = "USD"

            val state = viewModel.uiState.value
            assertEquals("USD", state.currencyCode)
            assertEquals(30_000L, state.balanceCents)
            assertEquals(listOf(CurrencyAmount(currency = "BRL", cents = 100_000L)), state.otherCurrencies)
        }

    @Test
    fun `GIVEN the main currency has no account WHEN created THEN the hero is replaced instead of showing zero`() =
        runTest {
            accounts.upsert(testAccount("usd", openingBalanceCents = 30_000L, currency = "USD"))

            val state = viewModel().uiState.value

            assertTrue(state.hasAccounts)
            assertTrue(state.noPrincipalAccounts)
            assertEquals(listOf(CurrencyAmount(currency = "USD", cents = 30_000L)), state.otherCurrencies)
        }

    @Test
    fun `GIVEN a main currency account left out of the total WHEN created THEN the hero stays`() = runTest {
        accounts.upsert(testAccount("off", includeInTotal = false))

        assertFalse(viewModel().uiState.value.noPrincipalAccounts)
    }

    @Test
    fun `GIVEN the only main currency account archived with movement this month WHEN created THEN the hero stays`() =
        runTest {
            accounts.upsert(testAccount("old", archived = true))
            accounts.upsert(testAccount("usd", openingBalanceCents = 30_000L, currency = "USD"))
            transactions.upsert(testTransaction("spent", accountId = "old", amountCents = -2_500L))

            val state = viewModel().uiState.value

            assertFalse(state.noPrincipalAccounts)
            assertEquals(2_500L, state.expenseCents)
            assertEquals(0L, state.balanceCents)
        }

    @Test
    fun `GIVEN the only main currency account archived without movement WHEN created THEN the hero is replaced`() =
        runTest {
            accounts.upsert(testAccount("old", archived = true))
            accounts.upsert(testAccount("usd", openingBalanceCents = 30_000L, currency = "USD"))

            assertTrue(viewModel().uiState.value.noPrincipalAccounts)
        }

    @Test
    fun `GIVEN pending entries in two currencies WHEN created THEN each keeps its currency and the sums split`() =
        runTest {
            givenAccount()
            accounts.upsert(testAccount("eur", currency = "EUR"))
            transactions.upsert(testTransaction("brl", amountCents = -4_000L, date = TEST_TODAY, settled = false))
            transactions.upsert(
                testTransaction("eur", accountId = "eur", amountCents = -9_000L, date = TEST_TODAY, settled = false),
            )

            val state = viewModel().uiState.value

            assertEquals(
                mapOf("brl" to "BRL", "eur" to "EUR"),
                state.toResolve.associate { it.entry.id to it.entry.currencyCode },
            )
            assertEquals(
                listOf(CurrencyAmount("BRL", -4_000L), CurrencyAmount("EUR", -9_000L)),
                state.toResolveTotals,
            )
            assertEquals(2, state.toResolveCount)
        }

    @Test
    fun `GIVEN accounts in two currencies WHEN created THEN the main currency ones come first with their own code`() =
        runTest {
            accounts.upsert(testAccount("eur", name = "Aaa", currency = "EUR"))
            accounts.upsert(testAccount("brl", name = "Zzz"))

            val listed = viewModel().uiState.value.accounts

            assertEquals(listOf("brl", "eur"), listed.map { it.id })
            assertEquals(listOf("BRL", "EUR"), listed.map { it.currencyCode })
        }

    @Test
    fun `GIVEN the other currencies label WHEN tapped THEN the accounts tab is requested`() = runTest {
        val viewModel = viewModel()

        viewModel.uiEvent.test {
            viewModel.openAccounts()
            assertEquals(RootTabSlot.ACCOUNTS, (awaitItem() as HomeUiEvent.OpenTab).slot)
        }
    }

    @Test
    fun `GIVEN pending entries WHEN created THEN the state has the pending totals and the sheet sum closes`() =
        runTest {
            givenAccount()
            transactions.upsert(testTransaction("earned", amountCents = 50_000L))
            transactions.upsert(testTransaction("spent", amountCents = -20_000L))
            transactions.upsert(
                testTransaction("toReceive", amountCents = 30_000L, date = LocalDate(2026, 6, 20), settled = false),
            )
            transactions.upsert(
                testTransaction("toPay", amountCents = -10_000L, date = LocalDate(2026, 6, 25), settled = false),
            )

            val state = viewModel().uiState.value

            assertEquals(30_000L, state.pendingIncomeCents)
            assertEquals(10_000L, state.pendingExpenseCents)
            val leftover = state.incomeCents + state.pendingIncomeCents - state.expenseCents -
                state.pendingExpenseCents
            assertEquals(state.forecastResultCents, leftover)
            assertEquals(leftover / state.daysLeft, state.freePerDayCents)
            assertEquals(3_125L, state.freePerDayCents)
        }

    @Test
    fun `GIVEN the last day of the month WHEN created THEN one day is left and the leftover is not divided`() =
        runTest {
            clock.today = LocalDate(2026, 6, 30)
            givenAccount()
            transactions.upsert(testTransaction("earned", amountCents = 60_000L, date = LocalDate(2026, 6, 15)))
            transactions.upsert(
                testTransaction("toPay", amountCents = -20_000L, date = LocalDate(2026, 6, 30), settled = false),
            )

            val state = viewModel().uiState.value

            assertEquals(1, state.daysLeft)
            assertEquals(20_000L, state.pendingExpenseCents)
            assertEquals(40_000L, state.forecastResultCents)
            assertEquals(40_000L, state.freePerDayCents)
        }

    @Test
    fun `GIVEN the sheet is open on the last day WHEN the day turns THEN the new month counts its own days`() =
        runTest {
            clock.today = LocalDate(2026, 6, 30)
            givenAccount()
            transactions.upsert(
                testTransaction("toPay", amountCents = -20_000L, date = LocalDate(2026, 6, 30), settled = false),
            )
            val viewModel = viewModel()
            assertEquals(1, viewModel.uiState.value.daysLeft)
            assertEquals(20_000L, viewModel.uiState.value.pendingExpenseCents)

            clock.today = LocalDate(2026, 7, 1)

            val state = viewModel.uiState.value
            assertEquals(LocalDate(2026, 7, 1), state.today)
            assertEquals(31, state.daysLeft)
            assertEquals(0L, state.pendingExpenseCents)
        }

    @Test
    fun `GIVEN expenses above income WHEN created THEN the state keeps the negative leftover and the pending`() =
        runTest {
            givenAccount()
            transactions.upsert(testTransaction("earned", amountCents = 10_000L))
            transactions.upsert(
                testTransaction("toPay", amountCents = -25_000L, date = LocalDate(2026, 6, 25), settled = false),
            )

            val state = viewModel().uiState.value

            assertEquals(-15_000L, state.forecastResultCents)
            assertEquals(25_000L, state.pendingExpenseCents)
            assertEquals(0L, state.freePerDayCents)
        }

    @Test
    fun `GIVEN another main currency WHEN created THEN the pending totals count only that currency`() = runTest {
        givenAccount()
        accounts.upsert(testAccount("usd", currency = "USD"))
        transactions.upsert(
            testTransaction("brl", amountCents = -4_000L, date = LocalDate(2026, 6, 20), settled = false),
        )
        transactions.upsert(testTransaction("usdIn", accountId = "usd", amountCents = 20_000L))
        transactions.upsert(
            testTransaction(
                "usdOut",
                accountId = "usd",
                amountCents = -9_000L,
                date = LocalDate(2026, 6, 20),
                settled = false,
            ),
        )

        val state = viewModel(principal = flowOf("USD")).uiState.value

        assertEquals("USD", state.currencyCode)
        assertEquals(20_000L, state.incomeCents)
        assertEquals(0L, state.pendingIncomeCents)
        assertEquals(9_000L, state.pendingExpenseCents)
        assertEquals(11_000L, state.forecastResultCents)
    }

    private suspend fun givenPaidAndPending() {
        givenAccount()
        transactions.upsert(testTransaction("paid"))
        transactions.upsert(testTransaction("pending", date = TEST_TODAY, settled = false))
    }

    @Test
    fun `GIVEN a paid entry WHEN marking it pending THEN it is pending and undo restores the exact payment`() = runTest {
        givenPaidAndPending()
        val viewModel = viewModel()

        viewModel.markEntryPending("paid")

        assertFalse(transactions.get("paid")!!.settled)
        assertEquals(listOf(HomeMessage.Pending), messenger.shown.map { it.message })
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
        assertEquals(listOf(HomeMessage.Paid), messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN an entry just marked pending WHEN a tap asks to pay at once THEN it stays pending`() = runTest {
        givenPaidAndPending()
        val viewModel = viewModel()

        viewModel.markEntryPending("paid")
        viewModel.payEntry("paid")

        assertFalse(transactions.get("paid")!!.settled)
        assertEquals(listOf(HomeMessage.Pending), messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN an installment paid ahead WHEN marking it pending THEN undo brings the payment back`() = runTest {
        givenPaidAndPending()
        transactions.upsert(testTransaction("ahead", date = LocalDate(2026, 7, 10)).copy(settled = true, seriesId = "s", installmentNumber = 2))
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
        assertEquals(listOf(HomeMessage.Failed), messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN an overdue entry WHEN paying THEN it asks and nothing is written until it is answered`() = runTest {
        givenAccount()
        transactions.upsert(testTransaction("late", date = LocalDate(2026, 6, 1), settled = false))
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
        transactions.upsert(testTransaction("late", date = LocalDate(2026, 6, 1), settled = false))
        val viewModel = viewModel()
        viewModel.payEntry("late")

        viewModel.confirmOverduePayment(OverduePayment.ON_ITS_DATE)
        viewModel.confirmOverduePayment(OverduePayment.TODAY)

        assertNull(viewModel.uiState.value.overduePayment)
        assertEquals(LocalDate(2026, 6, 1), transactions.get("late")?.date)
        assertTrue(transactions.get("late")!!.settled)
        assertEquals(listOf(HomeMessage.Paid), messenger.shown.map { it.message })
    }

    @Test
    fun `GIVEN the date was asked WHEN answering today THEN it moves to today and undo restores it`() = runTest {
        givenAccount()
        transactions.upsert(testTransaction("late", date = LocalDate(2026, 6, 1), settled = false))
        val viewModel = viewModel()
        viewModel.payEntry("late")

        viewModel.confirmOverduePayment(OverduePayment.TODAY)

        assertEquals(TEST_TODAY, transactions.get("late")?.date)
        assertTrue(transactions.get("late")!!.settled)
        assertEquals(listOf(HomeMessage.PaidToday), messenger.shown.map { it.message })
        messenger.shown.single().undo?.invoke()
        assertEquals(LocalDate(2026, 6, 1), transactions.get("late")?.date)
        assertFalse(transactions.get("late")!!.settled)
    }

    @Test
    fun `GIVEN the date was asked WHEN the entry goes away or stops being overdue THEN the question closes`() = runTest {
        givenAccount()
        transactions.upsert(testTransaction("late", date = LocalDate(2026, 6, 1), settled = false))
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

    @Test
    fun `GIVEN an empty home WHEN a return run is bringing data THEN it loads and keeps the choices`() = runTest {
        val syncing = MutableStateFlow(false)
        val viewModel = viewModel(resumeSync = syncing)
        viewModel.entryAnimationShown()

        syncing.value = true
        givenAccount()

        assertEquals(HomeStatus.Loading, viewModel.uiState.value.status)
        assertFalse(viewModel.uiState.value.animateEntry)

        syncing.value = false

        assertEquals(HomeStatus.Ready, viewModel.uiState.value.status)
        assertEquals(100_000L, viewModel.uiState.value.balanceCents)
        assertFalse(viewModel.uiState.value.animateEntry)
    }

    @Test
    fun `GIVEN unread alerts WHEN the count changes THEN the state follows it`() {
        val unread = MutableStateFlow(3)
        val viewModel = viewModel(alertsSupported = true, unreadAlerts = unread)
        assertEquals(3, viewModel.uiState.value.unreadAlerts)

        unread.value = 0

        assertEquals(0, viewModel.uiState.value.unreadAlerts)
    }

    @Test
    fun `GIVEN a count that failed to load WHEN retrying THEN the count is read again`() {
        var attempts = 0
        val viewModel = viewModel(
            alertsSupported = true,
            unreadAlerts = flow {
                if (attempts++ == 0) error("disk")
                emit(4)
            },
        )
        assertEquals(0, viewModel.uiState.value.unreadAlerts)

        viewModel.retry()

        assertEquals(4, viewModel.uiState.value.unreadAlerts)
    }

    @Test
    fun `GIVEN the bell WHEN tapped THEN the notifications area opens`() = runTest {
        val viewModel = viewModel(alertsSupported = true)

        viewModel.uiEvent.test {
            viewModel.executeIntent(HomeIntent.OpenNotifications)

            assertEquals(HomeUiEvent.NavigateTo(NavigationModel(NotificationsNavKey)), awaitItem())
        }
    }

    @Test
    fun `GIVEN something to notify WHEN the explanation was never shown THEN it is asked only once`() = runTest {
        givenAccount()
        transactions.upsert(testTransaction("later", date = LocalDate(2026, 6, 20), settled = false))
        val alertPreferences = FakeAlertPreferencesRepository()
        val viewModel = viewModel(alertsSupported = true, alertPreferences = alertPreferences)
        assertTrue(viewModel.uiState.value.explanationPending)

        viewModel.executeIntent(HomeIntent.NotificationsExplained)

        assertFalse(viewModel.uiState.value.explanationPending)
        assertTrue(alertPreferences.explanationShown.value)
        val again = viewModel(alertsSupported = true, alertPreferences = alertPreferences)
        assertFalse(again.uiState.value.explanationPending)
    }

    @Test
    fun `GIVEN nothing to notify or no support WHEN created THEN the explanation is not asked`() = runTest {
        givenAccount()
        transactions.upsert(testTransaction("spent"))
        val idle = viewModel(alertsSupported = true, alertPreferences = FakeAlertPreferencesRepository())
        assertFalse(idle.uiState.value.explanationPending)

        transactions.upsert(testTransaction("later", date = LocalDate(2026, 6, 20), settled = false))

        assertTrue(idle.uiState.value.explanationPending)
        val unsupported = viewModel(alertPreferences = FakeAlertPreferencesRepository())
        assertFalse(unsupported.uiState.value.explanationPending)
    }

    @Test
    fun `GIVEN a card with a closing day WHEN created THEN the explanation is asked`() = runTest {
        accounts.upsert(testAccount("card").copy(statementClosingDay = 10))

        val viewModel = viewModel(alertsSupported = true, alertPreferences = FakeAlertPreferencesRepository())

        assertTrue(viewModel.uiState.value.explanationPending)
    }
}
