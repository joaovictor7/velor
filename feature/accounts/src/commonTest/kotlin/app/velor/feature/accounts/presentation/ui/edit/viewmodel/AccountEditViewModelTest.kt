package app.velor.feature.accounts.presentation.ui.edit.viewmodel

import kotlin.time.Instant
import androidx.lifecycle.ViewModelStore
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.AmountKey
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.repository.FinancialAccountRepository
import app.velor.core.domain.finance.model.InstitutionCatalog
import app.velor.core.domain.finance.usecase.SaveAccountUseCase
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeInstitutionRepository
import app.velor.core.testing.messaging.RecordingMessenger
import app.velor.core.testing.finance.FakePrincipalCurrencyRepository
import app.velor.core.testing.finance.SequentialIdGenerator
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.accounts.analytic.screen.AccountEditScreenAnalytic
import app.velor.feature.accounts.presentation.message.AccountMessage
import app.velor.feature.accounts.presentation.BRADESCO
import app.velor.feature.accounts.presentation.CAIXA
import app.velor.feature.accounts.presentation.INTER
import app.velor.feature.accounts.presentation.ITAU
import app.velor.feature.accounts.presentation.NUBANK
import app.velor.feature.accounts.presentation.SANTANDER
import app.velor.feature.accounts.presentation.TEST_NOW
import app.velor.feature.accounts.presentation.TEST_TODAY
import app.velor.feature.accounts.presentation.testAccount
import app.velor.feature.accounts.presentation.testTransaction
import dev.mokkery.MockMode
import dev.mokkery.mock
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.rule.SeriesWrite
import app.velor.core.domain.finance.usecase.ArchiveAccountUseCase
import app.velor.core.domain.finance.usecase.DeleteAccountUseCase
import app.velor.core.domain.finance.usecase.ObserveLedgerUseCase
import app.velor.core.testing.finance.FakeLedgerReadingRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountEditViewModelTest : BaseTest() {

    private val transactions = FakeFinancialTransactionRepository()
    private val accounts = FakeFinancialAccountRepository(transactions = transactions)
    private val principal = FakePrincipalCurrencyRepository()
    private val institutions = FakeInstitutionRepository()
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)
    private val ids = SequentialIdGenerator()
    private val messenger = RecordingMessenger<AccountMessage>()
    private val series = FakeTransactionSeriesRepository()
    private val dispatcher = UnconfinedTestDispatcher()

    private fun observeLedger() =
        ObserveLedgerUseCase(FakeLedgerReadingRepository(accounts, transactions), clock, dispatcher)

    private suspend fun givenAccount() {
        accounts.upsert(testAccount("a", openingBalanceCents = 10_000L))
    }

    private val messages get() = messenger.shown.map { it.message }

    private fun viewModel(
        accountId: String? = null,
        repository: FinancialAccountRepository = accounts,
    ) = AccountEditViewModel(
        accountId = accountId,
        analyticSender = analyticSender,
        accounts = repository,
        institutionRepository = institutions,
        principalCurrency = principal,
        saveAccount = SaveAccountUseCase(repository, transactions, clock, ids),
        archiveAccount = ArchiveAccountUseCase(repository, clock),
        deleteAccount = DeleteAccountUseCase(repository, transactions, series, clock),
        observeLedger = observeLedger(),
        series = series,
        clock = clock,
        ids = ids,
        messenger = messenger,
        computation = dispatcher,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, AccountEditScreenAnalytic),
    )

    private val state get() = lastViewModel!!.uiState.value
    private var lastViewModel: AccountEditViewModel? = null

    private fun create(accountId: String? = null) = viewModel(accountId).also { lastViewModel = it }

    private fun catalog() {
        institutions.catalog.value = InstitutionCatalog.Available(listOf(ITAU, BRADESCO))
    }

    @Test
    fun `GIVEN a new account WHEN created THEN the form is empty and not dirty`() {
        create()

        assertTrue(state.loaded)
        assertTrue(state.isNew)
        assertEquals("", state.form.name)
        assertTrue(state.form.includeInTotal)
        assertFalse(state.dirty)
    }

    @Test
    fun `GIVEN a stored account WHEN created THEN the form shows it and an unknown id is not found`() = runTest {
        accounts.upsert(testAccount("a", name = "Nubank", sigla = "NU", openingBalanceCents = -4_200L))

        create("a")
        assertFalse(state.isNew)
        assertEquals("Nubank", state.form.name)
        assertEquals(4_200L, state.form.balanceMagnitudeCents)
        assertTrue(state.form.balanceNegative)
        assertFalse(state.dirty)

        create("missing")
        assertTrue(state.notFound)
    }

    @Test
    fun `GIVEN a changed form WHEN asking to close THEN it asks to confirm and keep editing hides it`() = runTest {
        val viewModel = create()
        viewModel.setName("Carteira")

        viewModel.requestClose()
        assertTrue(state.dirty)
        assertTrue(state.discardConfirmVisible)
        assertFalse(state.closed)

        viewModel.keepEditing()
        assertFalse(state.discardConfirmVisible)
        assertEquals("Carteira", state.form.name)
    }

    @Test
    fun `GIVEN the discard confirmation WHEN discarding THEN the screen closes`() = runTest {
        val viewModel = create()
        viewModel.setName("Carteira")
        viewModel.requestClose()

        viewModel.discard()

        assertTrue(state.closed)
        assertTrue(accounts.stored.isEmpty())
    }

    @Test
    fun `GIVEN an unchanged form WHEN asking to close THEN it closes without asking`() = runTest {
        val viewModel = create()

        viewModel.requestClose()

        assertTrue(state.closed)
        assertFalse(state.discardConfirmVisible)
    }

    @Test
    fun `GIVEN a change that is typed back WHEN asking to close THEN the form is not dirty`() = runTest {
        accounts.upsert(testAccount("a", name = "Nubank"))
        val viewModel = create("a")

        viewModel.setName("Nubanc")
        viewModel.setName("Nubank")

        assertFalse(state.dirty)
    }

    @Test
    fun `GIVEN a blank name WHEN saving THEN the name error shows and nothing is written until typing again`() =
        runTest {
            val viewModel = create()
            viewModel.setSigla("nu")

            viewModel.save()

            assertTrue(state.nameError)
            assertFalse(state.saving)
            assertTrue(accounts.stored.isEmpty())

            viewModel.setName("Nubank")
            assertFalse(state.nameError)
        }

    @Test
    fun `GIVEN an untouched sigla WHEN the name changes THEN the sigla follows the name`() = runTest {
        val viewModel = create()

        viewModel.setName("Banco do Brasil")
        assertEquals("BB", state.form.sigla)

        viewModel.setName("Nubank")
        assertEquals("NU", state.form.sigla)
    }

    @Test
    fun `GIVEN a typed sigla WHEN the name changes THEN the typed sigla is kept`() = runTest {
        val viewModel = create()
        viewModel.setSigla("zz")

        viewModel.setName("Nubank")

        assertEquals("ZZ", state.form.sigla)
    }

    @Test
    fun `GIVEN a sigla cleared completely WHEN the name changes THEN the suggestion applies again`() = runTest {
        val viewModel = create()
        viewModel.setSigla("zz")
        viewModel.setSigla("")

        viewModel.setName("Nubank")

        assertEquals("NU", state.form.sigla)
    }

    @Test
    fun `GIVEN a stored account WHEN its name changes THEN the sigla is not touched`() = runTest {
        accounts.upsert(testAccount("a", name = "Nubank", sigla = "NU"))
        val viewModel = create("a")

        viewModel.setName("Banco do Brasil")

        assertEquals("NU", state.form.sigla)
    }

    @Test
    fun `GIVEN the suggestion in use by another account WHEN the name changes THEN the next letter is used`() =
        runTest {
            accounts.upsert(testAccount("other", sigla = "IN"))
            val viewModel = create()

            viewModel.setName("Inter")

            assertEquals("IT", state.form.sigla)
        }

    @Test
    fun `GIVEN a sigla error WHEN the name suggests a sigla THEN the error clears`() = runTest {
        val viewModel = create()
        viewModel.setName("N")
        viewModel.save()
        assertTrue(state.siglaError)

        viewModel.setName("Nubank")

        assertFalse(state.siglaError)
        assertEquals("NU", state.form.sigla)
    }

    @Test
    fun `GIVEN a sigla with one letter WHEN saving THEN the sigla error shows and clears when typing`() = runTest {
        val viewModel = create()
        viewModel.setName("Nubank")
        viewModel.setSigla("n")

        viewModel.save()

        assertTrue(state.siglaError)
        viewModel.setSigla("nu")
        assertFalse(state.siglaError)
        assertEquals("NU", state.form.sigla)
    }

    @Test
    fun `GIVEN a valid form WHEN saving THEN the account is written and the screen closes`() = runTest {
        val viewModel = create()
        viewModel.setName(" Nubank ")
        viewModel.setSigla("nu")
        "12345".forEach { viewModel.pressBalanceKey(AmountKey.Digits(it.toString())) }
        viewModel.pressBalanceKey(AmountKey.ToggleSign)

        viewModel.save()

        assertTrue(state.closed)

        val stored = accounts.stored.single()
        assertEquals("Nubank", stored.name)
        assertEquals("NU", stored.sigla)
        assertEquals(-12_345L, stored.openingBalanceCents)
        assertEquals(TEST_TODAY, stored.openingDate)
        assertFalse(state.saving)
    }

    @Test
    fun `GIVEN the write fails WHEN saving THEN the failure shows and the form stays so a new attempt is possible`() =
        runTest {
            val viewModel = create()
            viewModel.setName("Nubank")
            viewModel.setSigla("nu")
            accounts.failure = IllegalStateException("disk")

            viewModel.save()

            assertTrue(state.saveFailed)
            assertFalse(state.saving)
            assertEquals("Nubank", state.form.name)

            accounts.failure = null
            viewModel.save()
            assertFalse(state.saveFailed)
            assertEquals(1, accounts.stored.size)
        }

    @Test
    fun `GIVEN another active account with the same sigla WHEN typing it THEN it warns but still saves`() = runTest {
        accounts.upsert(testAccount("other", sigla = "NU"))
        val viewModel = create()
        viewModel.setName("Nubank 2")

        viewModel.setSigla("nu")
        assertTrue(state.siglaTaken)

        viewModel.save()

        assertTrue(state.closed)
        assertEquals(2, accounts.stored.size)
    }

    @Test
    fun `GIVEN an archived account or the own account with the sigla WHEN typing it THEN there is no warning`() =
        runTest {
            accounts.upsert(testAccount("old", sigla = "AR", archived = true))
            accounts.upsert(testAccount("a", sigla = "NU"))
            val viewModel = create("a")

            assertFalse(state.siglaTaken)
            viewModel.setSigla("ar")
            assertFalse(state.siglaTaken)
        }

    @Test
    fun `GIVEN the catalog unavailable WHEN opening the picker THEN it stays hidden and the form works by hand`() =
        runTest {
            val viewModel = create()

            assertFalse(state.institutionAvailable)
            viewModel.setInstitutionPickerVisible(true)
            assertFalse(state.institutionPickerVisible)

            viewModel.setName("Carteira")
            viewModel.setSigla("ca")
            viewModel.save()
            assertEquals(1, accounts.stored.size)
        }

    @Test
    fun `GIVEN the catalog available WHEN opening the picker THEN it lists and filters the institutions`() = runTest {
        val viewModel = create()
        catalog()

        assertTrue(state.institutionAvailable)
        viewModel.setInstitutionPickerVisible(true)
        assertTrue(state.institutionPickerVisible)
        assertEquals(2, state.institutionResults.size)

        viewModel.setInstitutionQuery("itau")
        assertEquals(listOf(ITAU), state.institutionResults)
    }

    @Test
    fun `GIVEN more matches than the limit WHEN opening the picker THEN the list is cut and says there is more`() =
        runTest {
            val many = (1..60).map { ITAU.copy(ispb = "ispb-$it", name = "Banco $it") }
            val viewModel = create()
            institutions.catalog.value = InstitutionCatalog.Available(many)

            viewModel.setInstitutionPickerVisible(true)

            assertEquals(50, state.institutionResults.size)
            assertTrue(state.institutionResultsTruncated)
            viewModel.setInstitutionQuery("Banco 60")
            assertFalse(state.institutionResultsTruncated)
        }

    @Test
    fun `GIVEN untouched name and sigla WHEN choosing an institution THEN both are suggested and editable`() =
        runTest {
            val viewModel = create()
            catalog()

            viewModel.selectInstitution(ITAU.ispb)

            assertEquals("Itaú", state.form.name)
            assertEquals("IT", state.form.sigla)
            assertEquals(ITAU.ispb, state.form.institutionIspb)
            assertEquals(0, state.selectedBankIndex)
            assertFalse(state.institutionPickerVisible)

            viewModel.setName("Itaú pessoal")
            viewModel.selectInstitution(BRADESCO.ispb)
            assertEquals("Itaú pessoal", state.form.name)
        }

    @Test
    fun `GIVEN a name already typed WHEN choosing an institution THEN the name is kept and the sigla suggested`() =
        runTest {
            val viewModel = create()
            catalog()
            viewModel.setName("Minha conta")

            viewModel.selectInstitution(ITAU.ispb)

            assertEquals("Minha conta", state.form.name)
            assertEquals("IT", state.form.sigla)
        }

    @Test
    fun `GIVEN a sigla already typed WHEN choosing an institution THEN the typed sigla is kept`() = runTest {
        val viewModel = create()
        catalog()
        viewModel.setSigla("xx")

        viewModel.selectInstitution(ITAU.ispb)

        assertEquals("XX", state.form.sigla)
        assertEquals("Itaú", state.form.name)
    }

    @Test
    fun `GIVEN a stored account WHEN choosing an institution THEN its name and sigla are never overwritten`() =
        runTest {
            accounts.upsert(testAccount("a", name = "Principal", sigla = "PR"))
            val viewModel = create("a")
            catalog()

            viewModel.selectInstitution(ITAU.ispb)

            assertEquals("Principal", state.form.name)
            assertEquals("PR", state.form.sigla)
            assertEquals(ITAU.ispb, state.form.institutionIspb)
        }

    @Test
    fun `GIVEN an institution chosen WHEN removing it THEN the link is cleared and an unknown one is ignored`() =
        runTest {
            val viewModel = create()
            catalog()
            viewModel.selectInstitution(ITAU.ispb)

            viewModel.selectInstitution("00000000")
            assertEquals(ITAU.ispb, state.form.institutionIspb)

            viewModel.selectInstitution(null)
            assertNull(state.form.institutionIspb)
            assertNull(state.selectedBankIndex)
        }

    @Test
    fun `GIVEN a new account WHEN created THEN it starts without a statement and saving never asks for one`() =
        runTest {
            val viewModel = create()
            viewModel.setName("Corrente")
            viewModel.setSigla("co")

            assertTrue(state.showSettleInstallments)
            assertFalse(state.form.settleInstallments)
            assertNull(state.form.statementClosingDay)
            assertFalse(state.statementTurnsOn)
            assertFalse(state.statementTurnsOff)

            viewModel.save()

            assertTrue(state.saved)
            assertNull(accounts.stored.single().settleInstallmentsFrom)
            assertNull(accounts.stored.single().statementClosingDay)
        }

    @Test
    fun `GIVEN a new account WHEN a closing day is picked and saved THEN the statement starts this month with it`() =
        runTest {
            val viewModel = create()
            viewModel.setName("Corrente")
            viewModel.setSigla("co")
            viewModel.setClosingSheetVisible(true)

            viewModel.selectClosingDay(25)

            assertEquals(25, state.form.statementClosingDay)
            assertTrue(state.form.settleInstallments)
            assertFalse(state.closingSheetVisible)
            assertFalse(state.statementTurnsOn)
            viewModel.save()

            assertEquals(LocalDate(2026, 6, 1), accounts.stored.single().settleInstallmentsFrom)
            assertEquals(25, accounts.stored.single().statementClosingDay)
        }

    @Test
    fun `GIVEN an account without a statement WHEN a day is picked THEN it warns that this month counts as paid`() =
        runTest {
            accounts.upsert(testAccount("a"))
            val viewModel = create("a")
            assertFalse(state.statementTurnsOn)

            viewModel.selectClosingDay(10)

            assertTrue(state.statementTurnsOn)
            assertFalse(state.statementTurnsOff)
            assertTrue(state.dirty)
            viewModel.save()
            assertEquals(LocalDate(2026, 6, 1), accounts.get("a")!!.settleInstallmentsFrom)
            assertEquals(10, accounts.get("a")!!.statementClosingDay)
        }

    @Test
    fun `GIVEN an account in the old mode WHEN opened and saved untouched THEN it stays as it was`() = runTest {
        accounts.upsert(testAccount("a", settleInstallmentsFrom = LocalDate(2026, 3, 1)))
        val viewModel = create("a")

        assertTrue(state.form.settleInstallments)
        assertNull(state.form.statementClosingDay)
        assertFalse(state.dirty)
        assertFalse(state.statementTurnsOn)
        assertFalse(state.statementTurnsOff)

        viewModel.setName("Outro nome")
        viewModel.save()

        assertEquals(LocalDate(2026, 3, 1), accounts.get("a")!!.settleInstallmentsFrom)
        assertNull(accounts.get("a")!!.statementClosingDay)
    }

    @Test
    fun `GIVEN an account in the old mode WHEN a day is informed THEN there is no warning and the start is kept`() =
        runTest {
            accounts.upsert(testAccount("a", settleInstallmentsFrom = LocalDate(2026, 3, 1)))
            val viewModel = create("a")

            viewModel.selectClosingDay(10)

            assertFalse(state.statementTurnsOn)
            assertFalse(state.statementTurnsOff)
            viewModel.save()
            assertEquals(LocalDate(2026, 3, 1), accounts.get("a")!!.settleInstallmentsFrom)
            assertEquals(10, accounts.get("a")!!.statementClosingDay)
        }

    @Test
    fun `GIVEN an account in the old mode WHEN cleared and saved THEN it warns and the statement is gone`() = runTest {
        accounts.upsert(testAccount("a", settleInstallmentsFrom = LocalDate(2026, 3, 1)))
        val viewModel = create("a")

        viewModel.clearStatement()

        assertFalse(state.form.settleInstallments)
        assertNull(state.form.statementClosingDay)
        assertTrue(state.statementTurnsOff)
        viewModel.save()
        assertNull(accounts.get("a")!!.settleInstallmentsFrom)
        assertNull(accounts.get("a")!!.statementClosingDay)
    }

    @Test
    fun `GIVEN an account with a day WHEN the day changes THEN there is no warning and the start is kept`() = runTest {
        accounts.upsert(
            testAccount("a", settleInstallmentsFrom = LocalDate(2026, 3, 1), statementClosingDay = 25),
        )
        val viewModel = create("a")
        assertEquals(25, state.form.statementClosingDay)

        viewModel.selectClosingDay(5)

        assertFalse(state.statementTurnsOn)
        assertFalse(state.statementTurnsOff)
        viewModel.save()
        assertEquals(LocalDate(2026, 3, 1), accounts.get("a")!!.settleInstallmentsFrom)
        assertEquals(5, accounts.get("a")!!.statementClosingDay)
    }

    @Test
    fun `GIVEN an account with a day WHEN cleared and saved THEN it warns and the day is gone`() = runTest {
        accounts.upsert(
            testAccount("a", settleInstallmentsFrom = LocalDate(2026, 3, 1), statementClosingDay = 25),
        )
        val viewModel = create("a")

        viewModel.clearStatement()

        assertTrue(state.statementTurnsOff)
        viewModel.save()
        assertNull(accounts.get("a")!!.settleInstallmentsFrom)
        assertNull(accounts.get("a")!!.statementClosingDay)
    }

    @Test
    fun `GIVEN an account with a statement WHEN the kind refuses one and it is cleared THEN the warning stays`() =
        runTest {
            accounts.upsert(
                testAccount(
                    "a",
                    kind = AccountKind.CHECKING,
                    settleInstallmentsFrom = LocalDate(2026, 3, 1),
                    statementClosingDay = 25,
                ),
            )
            val viewModel = create("a")

            viewModel.setKind(AccountKind.CASH)
            assertTrue(state.showSettleInstallments)
            assertTrue(state.settleWillTurnOff)
            viewModel.clearStatement()

            assertFalse(state.showSettleInstallments)
            assertFalse(state.settleWillTurnOff)
            assertTrue(state.statementTurnsOff)
            viewModel.save()
            assertNull(accounts.get("a")!!.settleInstallmentsFrom)
            assertNull(accounts.get("a")!!.statementClosingDay)
        }

    @Test
    fun `GIVEN a picked day WHEN the sheet opens and closes THEN the draft is kept and an invalid day is ignored`() =
        runTest {
            val viewModel = create()
            viewModel.selectClosingDay(12)

            viewModel.setClosingSheetVisible(true)
            assertTrue(state.closingSheetVisible)
            viewModel.selectClosingDay(0)
            viewModel.selectClosingDay(32)
            viewModel.setClosingSheetVisible(false)

            assertFalse(state.closingSheetVisible)
            assertEquals(12, state.form.statementClosingDay)
            assertTrue(state.form.settleInstallments)
        }

    @Test
    fun `GIVEN a kind that does not allow the statement WHEN opening the sheet THEN it stays closed`() = runTest {
        val viewModel = create()
        viewModel.setKind(AccountKind.CASH)

        assertFalse(state.showSettleInstallments)
        viewModel.setClosingSheetVisible(true)

        assertFalse(state.closingSheetVisible)
    }

    @Test
    fun `GIVEN the option on WHEN changing to a kind that does not allow it THEN it stays on with a warning`() =
        runTest {
            val viewModel = create()
            viewModel.selectClosingDay(10)

            viewModel.setKind(AccountKind.CASH)

            assertTrue(state.form.settleInstallments)
            assertTrue(state.showSettleInstallments)
            assertTrue(state.settleWillTurnOff)

            viewModel.setKind(AccountKind.CHECKING)
            assertFalse(state.settleWillTurnOff)
        }

    @Test
    fun `GIVEN the option on and a kind that does not allow it WHEN saving THEN the account is saved with it off`() =
        runTest {
            accounts.upsert(
                testAccount("a", kind = AccountKind.CHECKING, settleInstallmentsFrom = LocalDate(2026, 3, 1)),
            )
            val viewModel = create("a")
            viewModel.setKind(AccountKind.CASH)

            viewModel.save()

            assertNull(accounts.get("a")!!.settleInstallmentsFrom)
            assertEquals(AccountKind.CASH, accounts.get("a")!!.kind)
        }

    @Test
    fun `GIVEN a save that succeeded WHEN saving again THEN no second account is created`() = runTest {
        val viewModel = create()
        viewModel.setName("Nubank")
        viewModel.setSigla("nu")

        viewModel.save()
        viewModel.save()

        assertEquals(1, accounts.stored.size)
        assertTrue(state.saved)
    }

    @Test
    fun `GIVEN a failed save WHEN saving again THEN the account keeps the id of the form`() = runTest {
        val viewModel = create()
        viewModel.setName("Nubank")
        viewModel.setSigla("nu")
        accounts.failure = IllegalStateException("disk")
        viewModel.save()
        accounts.failure = null

        viewModel.save()
        viewModel.save()

        assertEquals(listOf("id-1"), accounts.stored.map { it.id })
    }

    @Test
    fun `GIVEN a stored balance WHEN typing the first digit THEN it replaces the stored value`() = runTest {
        accounts.upsert(testAccount("a", openingBalanceCents = -5_000L))
        val viewModel = create("a")
        assertTrue(state.balancePrefilled)

        viewModel.pressBalanceKey(AmountKey.Digits("7"))

        assertFalse(state.balancePrefilled)
        assertEquals(7L, state.form.balanceMagnitudeCents)
        assertFalse(state.form.balanceNegative)
    }

    @Test
    fun `GIVEN quick taps WHEN typing digits THEN every key accumulates on the current value`() = runTest {
        val viewModel = create()

        listOf("1", "2", "00", "3").forEach { viewModel.pressBalanceKey(AmountKey.Digits(it)) }
        assertEquals(12_003L, state.form.balanceMagnitudeCents)

        viewModel.pressBalanceKey(AmountKey.Backspace)
        assertEquals(1_200L, state.form.balanceMagnitudeCents)

        viewModel.pressBalanceKey(AmountKey.Clear)
        assertEquals(0L, state.form.balanceMagnitudeCents)
    }

    @Test
    fun `GIVEN a save in progress WHEN asking to close THEN the request is ignored until it finishes`() = runTest {
        val gate = CompletableDeferred<Unit>()
        val gated = object : FinancialAccountRepository by accounts {
            override suspend fun upsert(account: FinancialAccount) {
                gate.await()
                accounts.upsert(account)
            }
        }
        val viewModel = AccountEditViewModel(
            accountId = null,
            analyticSender = analyticSender,
            accounts = gated,
            institutionRepository = institutions,
            principalCurrency = principal,
            saveAccount = SaveAccountUseCase(gated, transactions, clock, ids),
            archiveAccount = ArchiveAccountUseCase(gated, clock),
            deleteAccount = DeleteAccountUseCase(gated, transactions, series, clock),
            observeLedger = observeLedger(),
            series = series,
            clock = clock,
            ids = ids,
            messenger = messenger,
            computation = dispatcher,
            asyncTaskUtils = AsyncTaskUtils(analyticSender, AccountEditScreenAnalytic),
        )
        viewModel.setName("Nubank")
        viewModel.setSigla("nu")

        viewModel.save()
        viewModel.requestClose()

        assertTrue(viewModel.uiState.value.saving)
        assertFalse(viewModel.uiState.value.discardConfirmVisible)
        assertFalse(viewModel.uiState.value.closed)

        gate.complete(Unit)
        assertTrue(viewModel.uiState.value.closed)
        assertEquals(1, accounts.stored.size)
    }

    @Test
    fun `GIVEN a stored account WHEN saving an edit THEN its opening date is preserved`() = runTest {
        accounts.upsert(testAccount("a"))
        val viewModel = create("a")
        viewModel.setName("Outro nome")

        viewModel.save()

        val stored = accounts.stored.single()
        assertEquals("Outro nome", stored.name)
        assertEquals(LocalDate(2026, 1, 1), stored.openingDate)
    }

    @Test
    fun `GIVEN a stored account WHEN it is deleted before saving THEN saving reports it as not found`() = runTest {
        accounts.upsert(testAccount("a"))
        val viewModel = create("a")
        viewModel.setName("Outro nome")
        accounts.delete("a", TEST_NOW)

        viewModel.save()

        assertTrue(state.notFound)
        assertTrue(accounts.stored.isEmpty())
    }

    @Test
    fun `GIVEN the read of the account fails WHEN created THEN it is a load failure that retry recovers from`() =
        runTest {
            val failing = object : FinancialAccountRepository by accounts {
                var fail = true

                override suspend fun get(id: String): FinancialAccount? {
                    if (fail) error("disk")
                    return accounts.get(id)
                }
            }
            accounts.upsert(testAccount("a"))
            val viewModel = AccountEditViewModel(
                accountId = "a",
                analyticSender = analyticSender,
                accounts = failing,
                institutionRepository = institutions,
                principalCurrency = principal,
                saveAccount = SaveAccountUseCase(accounts, transactions, clock, ids),
                archiveAccount = ArchiveAccountUseCase(accounts, clock),
                deleteAccount = DeleteAccountUseCase(accounts, transactions, series, clock),
                observeLedger = observeLedger(),
                series = series,
                clock = clock,
                ids = ids,
                messenger = messenger,
                computation = dispatcher,
                asyncTaskUtils = AsyncTaskUtils(analyticSender, AccountEditScreenAnalytic),
            )
            assertTrue(viewModel.uiState.value.loadFailed)
            assertFalse(viewModel.uiState.value.notFound)

            failing.fail = false
            viewModel.retry()

            assertFalse(viewModel.uiState.value.loadFailed)
            assertEquals("Conta a", viewModel.uiState.value.form.name)
        }

    @Test
    fun `GIVEN a stored account with the option on WHEN its kind forbids it THEN the switch still shows`() =
        runTest {
            accounts.upsert(testAccount("a", kind = AccountKind.CASH, settleInstallmentsFrom = LocalDate(2026, 3, 1)))

            create("a")

            assertTrue(state.showSettleInstallments)
        }

    @Test
    fun `GIVEN the catalog WHEN it arrives THEN the grid lists the featured banks in order`() = runTest {
        create()
        institutions.catalog.value =
            InstitutionCatalog.Available(listOf(SANTANDER, CAIXA, ITAU, BRADESCO, INTER, NUBANK))

        assertEquals(listOf(NUBANK, INTER, ITAU, BRADESCO, CAIXA), state.bankGrid)
        assertNull(state.selectedBankIndex)
    }

    @Test
    fun `GIVEN no catalog WHEN the form opens THEN there is no grid and nothing blocks saving`() = runTest {
        val viewModel = create()

        assertTrue(state.bankGrid.isEmpty())
        viewModel.setName("Carteira")
        viewModel.setSigla("ca")
        viewModel.save()
        assertEquals(1, accounts.stored.size)
    }

    @Test
    fun `GIVEN a stored account WHEN the catalog arrives late THEN the form stays clean`() =
        runTest {
            accounts.upsert(testAccount("a", name = "Meu banco", sigla = "SA", institutionIspb = SANTANDER.ispb))
            create("a")
            assertTrue(state.bankGrid.isEmpty())

            institutions.catalog.value = InstitutionCatalog.Available(listOf(NUBANK, SANTANDER))

            assertEquals(listOf(NUBANK, SANTANDER), state.bankGrid)
            assertEquals(1, state.selectedBankIndex)
            assertFalse(state.dirty)
            assertEquals("Meu banco", state.form.name)
            assertEquals("SA", state.form.sigla)
        }

    @Test
    fun `GIVEN a bank picked from the search WHEN not featured THEN it joins the grid selected`() = runTest {
        val viewModel = create()
        institutions.catalog.value = InstitutionCatalog.Available(listOf(NUBANK, SANTANDER))

        viewModel.selectInstitution(SANTANDER.ispb)

        assertEquals(listOf(NUBANK, SANTANDER), state.bankGrid)
        assertEquals(1, state.selectedBankIndex)
        viewModel.selectInstitution(NUBANK.ispb)
        assertEquals(listOf(NUBANK, SANTANDER), state.bankGrid)
        assertEquals(0, state.selectedBankIndex)
    }

    @Test
    fun `GIVEN a stored bank outside the featured ones WHEN picking another THEN the original stays in the grid`() =
        runTest {
            accounts.upsert(testAccount("a", institutionIspb = SANTANDER.ispb))
            val viewModel = create("a")
            institutions.catalog.value = InstitutionCatalog.Available(listOf(NUBANK, SANTANDER))

            viewModel.selectInstitution(NUBANK.ispb)

            assertEquals(listOf(NUBANK, SANTANDER), state.bankGrid)
            viewModel.selectInstitution(SANTANDER.ispb)
            assertEquals(SANTANDER.ispb, state.form.institutionIspb)
            assertFalse(state.dirty)
        }

    @Test
    fun `GIVEN the selected bank WHEN picking it again THEN the account keeps the bank`() = runTest {
        val viewModel = create()
        institutions.catalog.value = InstitutionCatalog.Available(listOf(NUBANK, SANTANDER))
        viewModel.selectInstitution(NUBANK.ispb)

        viewModel.selectInstitution(NUBANK.ispb)

        assertEquals(NUBANK.ispb, state.form.institutionIspb)
        assertEquals(0, state.selectedBankIndex)
    }

    @Test
    fun `GIVEN a new account WHEN created THEN it starts in the principal currency and is not dirty`() {
        principal.current.value = "USD"

        create()

        assertEquals("USD", state.form.currency)
        assertFalse(state.currencyLocked)
        assertFalse(state.dirty)
    }

    @Test
    fun `GIVEN a typed balance WHEN choosing another currency THEN the number is kept and the form changes`() {
        val viewModel = create()
        viewModel.pressBalanceKey(AmountKey.Digits("1"))
        viewModel.pressBalanceKey(AmountKey.Digits("5"))
        viewModel.setCurrencySheetVisible(true)
        assertTrue(state.currencySheetVisible)

        viewModel.selectCurrency("EUR")

        assertEquals("EUR", state.form.currency)
        assertEquals(15L, state.form.balanceMagnitudeCents)
        assertFalse(state.currencySheetVisible)
        assertTrue(state.dirty)
    }

    @Test
    fun `GIVEN a code that is not supported WHEN choosing it THEN the currency does not change`() {
        val viewModel = create()

        viewModel.selectCurrency("JPY")

        assertEquals("BRL", state.form.currency)
        assertFalse(state.dirty)
    }

    @Test
    fun `GIVEN a new account in euros WHEN saving THEN the account is stored in euros`() = runTest {
        val viewModel = create()
        viewModel.setName("Wise")
        viewModel.selectCurrency("EUR")

        viewModel.save()

        assertTrue(state.saved)
        assertEquals("EUR", accounts.stored.single().currency)
    }

    @Test
    fun `GIVEN an account with records WHEN created THEN the currency is locked and cannot be picked`() = runTest {
        accounts.upsert(testAccount("a", currency = "USD"))
        transactions.upsert(testTransaction("t", "a"))
        val viewModel = create("a")

        assertTrue(state.currencyLocked)
        assertEquals("USD", state.form.currency)
        viewModel.setCurrencySheetVisible(true)
        assertFalse(state.currencySheetVisible)
        viewModel.selectCurrency("EUR")
        assertEquals("USD", state.form.currency)
    }

    @Test
    fun `GIVEN an account without records WHEN created THEN the currency is free to change`() = runTest {
        accounts.upsert(testAccount("a", currency = "USD"))

        val viewModel = create("a")
        viewModel.selectCurrency("EUR")

        assertFalse(state.currencyLocked)
        assertEquals("EUR", state.form.currency)
        viewModel.save()
        assertEquals("EUR", accounts.stored.single().currency)
    }

    @Test
    fun `GIVEN a record created after opening WHEN saving another currency THEN the form locks`() =
        runTest {
            accounts.upsert(testAccount("a", currency = "USD"))
            val viewModel = create("a")
            viewModel.selectCurrency("EUR")
            transactions.upsert(testTransaction("t", "a"))

            viewModel.save()

            assertFalse(state.saved)
            assertFalse(state.saveFailed)
            assertTrue(state.currencyLocked)
            assertEquals("USD", state.form.currency)
            assertEquals("USD", accounts.stored.single().currency)
        }

    @Test
    fun `GIVEN a stored currency this version does not know WHEN saving THEN it is kept`() = runTest {
        accounts.upsert(testAccount("a", currency = "JPY"))
        val viewModel = create("a")
        assertEquals("JPY", state.form.currency)
        viewModel.setName("Outra")

        viewModel.save()

        assertTrue(state.saved)
        assertEquals("JPY", accounts.stored.single().currency)
    }

    @Test
    fun `GIVEN the accounts read fails WHEN the form is open THEN the person is told once and keeps what was typed`() =
        runTest {
            val broken = object : FinancialAccountRepository by accounts {
                override fun observeAll(): Flow<List<FinancialAccount>> = flow { throw IllegalStateException("read") }
            }
            val viewModel = AccountEditViewModel(
                accountId = null,
                analyticSender = analyticSender,
                accounts = broken,
                institutionRepository = institutions,
                principalCurrency = principal,
                saveAccount = SaveAccountUseCase(accounts, transactions, clock, ids),
                archiveAccount = ArchiveAccountUseCase(accounts, clock),
                deleteAccount = DeleteAccountUseCase(accounts, transactions, series, clock),
                observeLedger = observeLedger(),
                series = series,
                clock = clock,
                ids = ids,
                messenger = messenger,
                computation = dispatcher,
                asyncTaskUtils = AsyncTaskUtils(analyticSender, AccountEditScreenAnalytic),
            )

            viewModel.setName("Nubank")

            assertEquals("Nubank", viewModel.uiState.value.form.name)
            assertEquals(listOf(AccountMessage.ReadFailed), messenger.shown.map { it.message })
        }

    @Test
    fun `GIVEN suggestions from a bank WHEN choosing another bank THEN name and sigla are emptied`() = runTest {
        val viewModel = create()
        catalog()
        viewModel.selectInstitution(ITAU.ispb)

        viewModel.selectInstitution(null)

        assertEquals("", state.form.name)
        assertEquals("", state.form.sigla)
        assertNull(state.form.institutionIspb)
        assertNull(state.selectedBankIndex)
    }

    @Test
    fun `GIVEN a typed name and a bank WHEN choosing another bank THEN the sigla is suggested by the name`() = runTest {
        val viewModel = create()
        catalog()
        viewModel.setName("Minha conta")
        viewModel.selectInstitution(ITAU.ispb)
        assertEquals("IT", state.form.sigla)

        viewModel.selectInstitution(null)

        assertEquals("Minha conta", state.form.name)
        assertEquals("MC", state.form.sigla)
    }

    @Test
    fun `GIVEN a typed sigla and a bank WHEN choosing another bank THEN the sigla stays and the name is emptied`() =
        runTest {
            val viewModel = create()
            catalog()
            viewModel.setSigla("xx")
            viewModel.selectInstitution(ITAU.ispb)

            viewModel.selectInstitution(null)

            assertEquals("", state.form.name)
            assertEquals("XX", state.form.sigla)
        }

    @Test
    fun `GIVEN a stored account with a bank WHEN choosing another bank THEN name and sigla are intact`() = runTest {
        accounts.upsert(testAccount("a", name = "Principal", sigla = "PR", institutionIspb = ITAU.ispb))
        val viewModel = create("a")
        catalog()

        viewModel.selectInstitution(null)

        assertNull(state.form.institutionIspb)
        assertEquals("Principal", state.form.name)
        assertEquals("PR", state.form.sigla)
    }

    @Test
    fun `GIVEN no bank chosen WHEN choosing another bank THEN nothing is erased`() = runTest {
        val viewModel = create()
        catalog()
        viewModel.setName("Carteira")

        viewModel.selectInstitution(null)
        assertEquals("Carteira", state.form.name)
        assertEquals("CA", state.form.sigla)

        val other = create()
        other.setInstitutionPickerVisible(true)
        other.setInstitutionQuery("Banco Xpto")
        other.useTypedName()
        other.selectInstitution(null)

        assertEquals("Banco Xpto", state.form.name)
        assertEquals("BX", state.form.sigla)
    }

    @Test
    fun `GIVEN a search without the bank WHEN using the typed name THEN it fills the form and closes the picker`() =
        runTest {
            val viewModel = create()
            catalog()
            viewModel.selectInstitution(ITAU.ispb)
            viewModel.setInstitutionPickerVisible(true)
            viewModel.setInstitutionQuery("  Banco Xpto  ")

            viewModel.useTypedName()

            assertNull(state.form.institutionIspb)
            assertEquals("Banco Xpto", state.form.name)
            assertEquals("BX", state.form.sigla)
            assertFalse(state.institutionPickerVisible)
            assertEquals("", state.institutionQuery)
        }

    @Test
    fun `GIVEN a long typed name WHEN using it THEN it is trimmed to the name limit`() = runTest {
        val viewModel = create()
        viewModel.setInstitutionQuery("  " + "a".repeat(39) + " bbbb")

        viewModel.useTypedName()

        assertEquals("a".repeat(39), state.form.name)

        val other = create()
        other.setInstitutionQuery("x".repeat(50))
        other.useTypedName()

        assertEquals("x".repeat(40), state.form.name)
    }

    @Test
    fun `GIVEN the sigla of the typed name in use WHEN using it THEN another one is suggested`() = runTest {
        accounts.upsert(testAccount("a", sigla = "BX"))
        val viewModel = create()
        viewModel.setInstitutionQuery("Banco Xpto")

        viewModel.useTypedName()

        assertEquals("BA", state.form.sigla)
    }

    @Test
    fun `GIVEN an edited name or sigla WHEN using the typed name THEN what was edited is kept`() = runTest {
        val named = create()
        named.setName("Minha conta")
        named.setInstitutionQuery("Banco Xpto")
        named.useTypedName()

        assertEquals("Minha conta", state.form.name)
        assertEquals("MC", state.form.sigla)

        val initialed = create()
        initialed.setSigla("xx")
        initialed.setInstitutionQuery("Banco Xpto")
        initialed.useTypedName()

        assertEquals("Banco Xpto", state.form.name)
        assertEquals("XX", state.form.sigla)
    }

    @Test
    fun `GIVEN a blank search WHEN using the typed name THEN nothing changes`() = runTest {
        val viewModel = create()
        catalog()
        viewModel.selectInstitution(ITAU.ispb)
        viewModel.setInstitutionPickerVisible(true)
        viewModel.setInstitutionQuery("   ")
        val before = state.form

        viewModel.useTypedName()

        assertEquals(before, state.form)
        assertTrue(state.institutionPickerVisible)
    }

    @Test
    fun `GIVEN the picker WHEN searching THEN the typed name is offered only without results`() = runTest {
        val viewModel = create()
        catalog()
        viewModel.setInstitutionPickerVisible(true)
        assertFalse(state.offersTypedName)

        viewModel.setInstitutionQuery("Itaú")
        assertFalse(state.offersTypedName)

        viewModel.setInstitutionQuery("Banco Xpto")
        assertTrue(state.offersTypedName)

        viewModel.setInstitutionQuery("   ")
        assertFalse(state.offersTypedName)
    }

    @Test
    fun `GIVEN an account with transactions WHEN asking to delete THEN the confirmation never opens`() = runTest {
        givenAccount()
        transactions.upsert(testTransaction("t", "a"))
        val viewModel = create("a")

        viewModel.requestDelete()

        assertFalse(state.canDelete)
        assertFalse(state.deleteConfirmVisible)
    }

    @Test
    fun `GIVEN an account without transactions WHEN confirming the delete THEN it is deleted and Desfazer restores`() =
        runTest {
            givenAccount()
            val viewModel = create("a")

            viewModel.requestDelete()
            assertTrue(state.deleteConfirmVisible)
            viewModel.confirmDelete()

            assertEquals(listOf(AccountMessage.Deleted), messages)
            assertTrue(state.leaving)
            assertTrue(accounts.stored.isEmpty())
            assertFalse(state.deleteConfirmVisible)
            assertFalse(state.busy)

            messenger.shown.single().undo?.invoke()
            assertEquals(listOf("a"), accounts.stored.map { it.id })
        }

    @Test
    fun `GIVEN the confirmation open WHEN dismissing THEN the account stays`() = runTest {
        givenAccount()
        val viewModel = create("a")
        viewModel.requestDelete()

        viewModel.dismissDelete()

        assertFalse(state.deleteConfirmVisible)
        assertEquals(1, accounts.stored.size)
    }

    @Test
    fun `GIVEN a transaction arrives after the confirmation opened WHEN confirming THEN the delete is blocked`() =
        runTest {
            givenAccount()
            val viewModel = create("a")
            viewModel.requestDelete()
            transactions.upsert(testTransaction("t", "a"))

            viewModel.confirmDelete()

            assertEquals(listOf(AccountMessage.DeleteBlocked), messages)
            assertFalse(state.leaving)
            assertEquals(1, accounts.stored.size)
            assertFalse(state.busy)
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
        val viewModel = create("a")
        viewModel.requestDelete()

        viewModel.confirmDelete()

        assertEquals(listOf(AccountMessage.DeleteBlocked), messages)
        assertEquals(1, accounts.stored.size)
    }

    private suspend fun stored(id: String = "a") = accounts.get(id)!!

    @Test
    fun `GIVEN a typed form WHEN archiving and undoing THEN nothing typed is written`() = runTest {
        givenAccount()
        val viewModel = create("a")
        viewModel.setName("Digitado")

        viewModel.toggleArchive()
        viewModel.discard()

        assertEquals(listOf(AccountMessage.Archived), messages)
        assertTrue(state.archived)
        assertEquals("Digitado", state.form.name)
        assertTrue(state.leaving)
        assertFalse(state.busy)
        assertEquals("Conta a", stored().name)
        assertEquals(TEST_NOW, stored().archivedAt)

        messenger.shown.single().undo?.invoke()

        assertFalse(state.archived)
        assertNull(stored().archivedAt)
        assertEquals("Digitado", state.form.name)
    }

    @Test
    fun `GIVEN an archived account WHEN unarchiving and undoing THEN it goes back to the archived ones`() = runTest {
        accounts.upsert(testAccount("a", archived = true))
        val viewModel = create("a")
        assertTrue(state.archived)

        viewModel.toggleArchive()

        assertEquals(listOf(AccountMessage.Unarchived), messages)
        assertFalse(state.archived)

        messenger.shown.single().undo?.invoke()

        assertTrue(state.archived)
        assertEquals(TEST_NOW, stored().archivedAt)
    }

    @Test
    fun `GIVEN an account just archived WHEN saving the form THEN nothing is written`() = runTest {
        givenAccount()
        val viewModel = create("a")
        viewModel.setName("Digitado")
        viewModel.toggleArchive()
        viewModel.discard()

        viewModel.save()

        assertEquals("Conta a", stored().name)
        assertEquals(TEST_NOW, stored().archivedAt)
    }

    @Test
    fun `GIVEN the write fails WHEN archiving THEN the failure shows and the screen is not left busy`() = runTest {
        givenAccount()
        val failing = object : FinancialAccountRepository by accounts {
            override suspend fun upsert(account: FinancialAccount) = error("disk")
        }
        lastViewModel = viewModel("a", failing)

        lastViewModel!!.toggleArchive()

        assertEquals(listOf(AccountMessage.Failed), messages)
        assertFalse(state.busy)
        assertTrue(state.idle)
        assertFalse(state.archived)
    }

    @Test
    fun `GIVEN an archive in progress WHEN acting again THEN everything is ignored until it finishes`() = runTest {
        givenAccount()
        val gate = CompletableDeferred<Unit>()
        var writes = 0
        val gated = object : FinancialAccountRepository by accounts {
            override suspend fun upsert(account: FinancialAccount) {
                writes++
                gate.await()
                accounts.upsert(account)
            }
        }
        val viewModel = viewModel("a", gated).also { lastViewModel = it }
        viewModel.setName("Digitado")
        viewModel.toggleArchive()
        viewModel.discard()
        assertTrue(state.busy)

        viewModel.toggleArchive()
        viewModel.save()
        viewModel.requestClose()
        viewModel.requestDelete()
        viewModel.confirmDelete()

        assertFalse(state.saving)
        assertFalse(state.discardConfirmVisible)
        assertFalse(state.deleteConfirmVisible)
        assertFalse(state.closed)
        gate.complete(Unit)
        assertEquals(1, writes)
        assertEquals(listOf(AccountMessage.Archived), messages)
        assertEquals("Conta a", stored().name)
        assertFalse(state.busy)
    }

    @Test
    fun `GIVEN a new account WHEN asking to archive or delete THEN nothing happens`() = runTest {
        givenAccount()
        val viewModel = create()

        viewModel.toggleArchive()
        viewModel.requestDelete()
        viewModel.confirmDelete()

        assertFalse(state.canManage)
        assertFalse(state.deleteConfirmVisible)
        assertFalse(state.leaving)
        assertTrue(messages.isEmpty())
        assertNull(stored().archivedAt)
    }

    @Test
    fun `GIVEN a deletable account WHEN a transaction arrives THEN it can no longer be deleted`() = runTest {
        givenAccount()
        create("a")
        assertTrue(state.canDelete)

        transactions.upsert(testTransaction("t", "a"))

        assertFalse(state.canDelete)
    }

    @Test
    fun `GIVEN a deletable account WHEN a series arrives THEN it can no longer be deleted`() = runTest {
        givenAccount()
        create("a")
        assertTrue(state.canDelete)

        series.apply(
            SeriesWrite(
                series = TransactionSeries(
                    id = "s", kind = SeriesKind.MONTHLY, accountId = "a", categoryId = "c", amountCents = 1_000L,
                    startDate = TEST_TODAY, createdAt = TEST_NOW, updatedAt = TEST_NOW,
                ),
                at = TEST_NOW,
            ),
        )

        assertFalse(state.canDelete)
    }

    @Test
    fun `GIVEN the catalog WHEN choosing banks THEN the logo follows the bank`() = runTest {
        create()
        catalog()
        val viewModel = lastViewModel!!

        viewModel.selectInstitution(ITAU.ispb)
        assertEquals(ITAU.logoUrl, state.logoUrl)

        viewModel.selectInstitution(BRADESCO.ispb)
        assertNull(state.logoUrl)

        viewModel.selectInstitution(ITAU.ispb)
        viewModel.selectInstitution(null)
        assertNull(state.logoUrl)
    }

    @Test
    fun `GIVEN a stored bank and no catalog WHEN opening THEN there is no logo`() = runTest {
        accounts.upsert(testAccount("a", institutionIspb = ITAU.ispb))

        create("a")

        assertNull(state.logoUrl)
    }

    private fun savedSigla() = accounts.stored.single().sigla

    @Test
    fun `GIVEN a bank with logo and a one letter name WHEN saving THEN the sigla of the bank is used`() = runTest {
        val viewModel = create()
        catalog()
        viewModel.selectInstitution(ITAU.ispb)
        viewModel.setName("A")
        assertEquals("A", state.form.sigla)

        viewModel.save()

        assertFalse(state.siglaError)
        assertEquals("IT", savedSigla())
    }

    @Test
    fun `GIVEN a bank with logo and a name of emoji only WHEN saving THEN the sigla of the bank is used`() = runTest {
        val viewModel = create()
        catalog()
        viewModel.selectInstitution(ITAU.ispb)
        viewModel.setName("\uD83D\uDCB0")
        assertEquals("", state.form.sigla)

        viewModel.save()

        assertEquals("IT", savedSigla())
    }

    @Test
    fun `GIVEN a bank with logo and an emptied sigla WHEN saving THEN the sigla comes from the name`() = runTest {
        val viewModel = create()
        catalog()
        viewModel.selectInstitution(ITAU.ispb)
        viewModel.setName("Minha conta")
        viewModel.setSigla("")

        viewModel.save()

        assertEquals("MC", savedSigla())
    }

    @Test
    fun `GIVEN a bank with logo and no two letters anywhere WHEN saving THEN the sigla is padded`() = runTest {
        val numbered = ITAU.copy(ispb = "12345678", name = "7")
        institutions.catalog.value = InstitutionCatalog.Available(listOf(numbered))
        val viewModel = create()
        viewModel.selectInstitution(numbered.ispb)
        viewModel.setName("A")

        viewModel.save()

        assertEquals("A-", savedSigla())
    }

    @Test
    fun `GIVEN a bank without logo and a one letter sigla WHEN saving THEN the sigla error shows`() = runTest {
        val viewModel = create()
        catalog()
        viewModel.selectInstitution(BRADESCO.ispb)
        viewModel.setName("A")
        viewModel.setSigla("B")

        viewModel.save()

        assertTrue(state.siglaError)
        assertTrue(accounts.stored.isEmpty())

        viewModel.selectInstitution(BRADESCO.ispb)
        assertTrue(state.siglaError)

        viewModel.selectInstitution(ITAU.ispb)
        assertFalse(state.siglaError)
    }

    @Test
    fun `GIVEN a sigla in use WHEN the bank has a logo THEN there is no warning`() = runTest {
        accounts.upsert(testAccount("a", sigla = "IT"))
        val viewModel = create()
        catalog()

        viewModel.selectInstitution(ITAU.ispb)
        assertTrue(state.siglaTaken)
        assertFalse(state.siglaWarning)

        viewModel.selectInstitution(BRADESCO.ispb)
        viewModel.setSigla("it")
        assertTrue(state.siglaWarning)

        viewModel.selectInstitution(ITAU.ispb)
        assertFalse(state.siglaWarning)
    }


    @Test
    fun `GIVEN a name error WHEN an institution suggests the name THEN the error clears`() = runTest {
        val viewModel = create()
        catalog()
        viewModel.save()
        assertTrue(state.nameError)

        viewModel.selectInstitution(BRADESCO.ispb)

        assertEquals("Bradesco", state.form.name)
        assertFalse(state.nameError)
    }

    @Test
    fun `GIVEN a sigla error WHEN an institution suggests the sigla THEN the error clears`() = runTest {
        val viewModel = create()
        catalog()
        viewModel.setName("N")
        viewModel.save()
        assertTrue(state.siglaError)

        viewModel.selectInstitution(BRADESCO.ispb)

        assertEquals("BR", state.form.sigla)
        assertFalse(state.siglaError)
    }

    @Test
    fun `GIVEN a typed name with an error WHEN choosing an institution THEN the error stays`() = runTest {
        val viewModel = create()
        catalog()
        viewModel.setName(" ")
        viewModel.save()

        viewModel.selectInstitution(BRADESCO.ispb)

        assertEquals(" ", state.form.name)
        assertTrue(state.nameError)
    }

    @Test
    fun `GIVEN a typed sigla with an error WHEN using the typed name THEN the error stays`() = runTest {
        catalog()
        val viewModel = create()
        viewModel.setName("Nubank")
        viewModel.setSigla("n")
        viewModel.save()
        viewModel.setInstitutionQuery("Banco Xpto")

        viewModel.useTypedName()

        assertEquals("N", state.form.sigla)
        assertTrue(state.siglaError)
    }

    @Test
    fun `GIVEN a name error WHEN using the typed name THEN the error clears`() = runTest {
        catalog()
        val viewModel = create()
        viewModel.save()
        assertTrue(state.nameError)
        viewModel.setInstitutionQuery("Banco Xpto")

        viewModel.useTypedName()

        assertEquals("Banco Xpto", state.form.name)
        assertFalse(state.nameError)
    }

    @Test
    fun `GIVEN a delete in progress WHEN watching the state THEN deleting is on until it ends`() = runTest {
        givenAccount()
        val gate = CompletableDeferred<Unit>()
        val gated = object : FinancialAccountRepository by accounts {
            override suspend fun delete(id: String, deletedAt: Instant) {
                gate.await()
                accounts.delete(id, deletedAt)
            }
        }
        val viewModel = viewModel("a", gated).also { lastViewModel = it }
        viewModel.requestDelete()

        viewModel.confirmDelete()

        assertTrue(state.deleting)
        assertTrue(state.busy)
        gate.complete(Unit)
        assertFalse(state.deleting)
        assertFalse(state.busy)
        assertTrue(state.leaving)
    }

    @Test
    fun `GIVEN the write fails WHEN deleting THEN deleting is turned off`() = runTest {
        givenAccount()
        val viewModel = create("a")
        viewModel.requestDelete()
        accounts.failure = IllegalStateException("disk")

        viewModel.confirmDelete()

        assertEquals(listOf(AccountMessage.Failed), messages)
        assertFalse(state.deleting)
        assertFalse(state.busy)
        assertFalse(state.leaving)
    }

    @Test
    fun `GIVEN an archive in progress WHEN watching the state THEN deleting stays off`() = runTest {
        givenAccount()
        val gate = CompletableDeferred<Unit>()
        val gated = object : FinancialAccountRepository by accounts {
            override suspend fun upsert(account: FinancialAccount) {
                gate.await()
                accounts.upsert(account)
            }
        }
        val viewModel = viewModel("a", gated).also { lastViewModel = it }

        viewModel.toggleArchive()

        assertTrue(state.busy)
        assertFalse(state.deleting)
        gate.complete(Unit)
        assertFalse(state.busy)
    }

    @Test
    fun `GIVEN an unchanged form WHEN archiving THEN it writes and announces and leaves`() = runTest {
        givenAccount()
        val viewModel = create("a")

        viewModel.toggleArchive()

        assertFalse(state.discardConfirmVisible)
        assertEquals(TEST_NOW, stored().archivedAt)
        assertEquals(listOf(AccountMessage.Archived), messages)
        assertTrue(state.leaving)
        assertFalse(state.closed)
    }

    @Test
    fun `GIVEN a changed form WHEN archiving is cancelled THEN nothing is archived even after a later discard`() =
        runTest {
            givenAccount()
            val viewModel = create("a")
            viewModel.setName("Digitado")

            viewModel.toggleArchive()

            assertTrue(state.discardConfirmVisible)
            assertNull(stored().archivedAt)
            assertTrue(messages.isEmpty())

            viewModel.keepEditing()

            assertFalse(state.discardConfirmVisible)
            assertEquals("Digitado", state.form.name)
            assertNull(stored().archivedAt)
            assertFalse(state.leaving)

            viewModel.requestClose()
            viewModel.discard()

            assertTrue(state.closed)
            assertFalse(state.leaving)
            assertNull(stored().archivedAt)
            assertTrue(messages.isEmpty())
        }

    @Test
    fun `GIVEN a changed form WHEN the discard is confirmed for archiving THEN it leaves without closing`() = runTest {
        givenAccount()
        val viewModel = create("a")
        viewModel.setName("Digitado")
        viewModel.toggleArchive()

        viewModel.discard()

        assertEquals(TEST_NOW, stored().archivedAt)
        assertEquals("Conta a", stored().name)
        assertTrue(state.leaving)
        assertFalse(state.closed)
        assertFalse(state.discardConfirmVisible)
    }

    @Test
    fun `GIVEN the write fails WHEN the discard is confirmed for archiving THEN it stays with the typed form`() =
        runTest {
            givenAccount()
            val viewModel = create("a")
            viewModel.setName("Digitado")
            viewModel.toggleArchive()
            accounts.failure = IllegalStateException("disk")

            viewModel.discard()

            assertEquals(listOf(AccountMessage.Failed), messages)
            assertFalse(state.leaving)
            assertFalse(state.closed)
            assertFalse(state.busy)
            assertFalse(state.discardConfirmVisible)
            assertEquals("Digitado", state.form.name)
            assertTrue(state.dirty)
        }

    @Test
    fun `GIVEN an archived account WHEN unarchiving unchanged THEN it neither leaves nor asks to discard`() = runTest {
        accounts.upsert(testAccount("a", archived = true))
        val viewModel = create("a")

        viewModel.toggleArchive()

        assertNull(stored().archivedAt)
        assertFalse(state.leaving)
        assertFalse(state.discardConfirmVisible)
    }

    @Test
    fun `GIVEN an archived account with changes WHEN unarchiving THEN it neither leaves nor asks to discard`() =
        runTest {
            accounts.upsert(testAccount("a", archived = true))
            val viewModel = create("a")
            viewModel.setName("Digitado")

            viewModel.toggleArchive()

            assertNull(stored().archivedAt)
            assertEquals("Conta a", stored().name)
            assertEquals("Digitado", state.form.name)
            assertFalse(state.leaving)
            assertFalse(state.discardConfirmVisible)
        }

    @Test
    fun `GIVEN the screen leaving WHEN closing or toggling the archive again THEN both are ignored`() = runTest {
        givenAccount()
        val viewModel = create("a")
        viewModel.toggleArchive()

        viewModel.requestClose()
        viewModel.toggleArchive()

        assertTrue(state.leaving)
        assertFalse(state.closed)
        assertFalse(state.discardConfirmVisible)
        assertEquals(TEST_NOW, stored().archivedAt)
        assertEquals(listOf(AccountMessage.Archived), messages)
    }

    @Test
    fun `GIVEN a changed form WHEN deleting THEN it leaves without asking to discard`() = runTest {
        givenAccount()
        val viewModel = create("a")
        viewModel.setName("Digitado")

        viewModel.requestDelete()
        viewModel.confirmDelete()

        assertTrue(state.leaving)
        assertFalse(state.dirty)
        assertFalse(state.discardConfirmVisible)
        assertFalse(state.closed)
        assertTrue(accounts.stored.isEmpty())
    }

    @Test
    fun `GIVEN the screen gone after archiving WHEN undoing THEN the account is restored`() = runTest {
        givenAccount()
        val viewModel = create("a")
        val store = ViewModelStore().apply { put("edit", viewModel) }
        viewModel.toggleArchive()

        store.clear()
        messenger.shown.single().undo?.invoke()

        assertNull(stored().archivedAt)
    }

    @Test
    fun `GIVEN the screen gone after deleting WHEN undoing THEN the account is restored`() = runTest {
        givenAccount()
        val viewModel = create("a")
        val store = ViewModelStore().apply { put("edit", viewModel) }
        viewModel.requestDelete()
        viewModel.confirmDelete()
        assertTrue(accounts.stored.isEmpty())

        store.clear()
        messenger.shown.single().undo?.invoke()

        assertEquals("Conta a", stored().name)
    }
}
