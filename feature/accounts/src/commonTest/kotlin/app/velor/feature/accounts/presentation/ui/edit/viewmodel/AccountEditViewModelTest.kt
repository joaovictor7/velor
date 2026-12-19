package app.velor.feature.accounts.presentation.ui.edit.viewmodel

import app.cash.turbine.test
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.InstitutionCatalog
import app.velor.core.domain.finance.usecase.SaveAccountUseCase
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeInstitutionRepository
import app.velor.core.testing.finance.SequentialIdGenerator
import app.velor.core.ui.util.AsyncTaskUtils
import app.velor.feature.accounts.analytic.screen.AccountEditScreenAnalytic
import app.velor.feature.accounts.presentation.BRADESCO
import app.velor.feature.accounts.presentation.ITAU
import app.velor.feature.accounts.presentation.TEST_NOW
import app.velor.feature.accounts.presentation.TEST_TODAY
import app.velor.feature.accounts.presentation.testAccount
import dev.mokkery.MockMode
import dev.mokkery.mock
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class AccountEditViewModelTest : BaseTest() {

    private val accounts = FakeFinancialAccountRepository()
    private val transactions = FakeFinancialTransactionRepository()
    private val institutions = FakeInstitutionRepository()
    private val clock = FakeFinanceClock(today = TEST_TODAY, now = TEST_NOW)
    private val analyticSender = mock<AnalyticSender>(MockMode.autoUnit)

    private fun viewModel(accountId: String? = null) = AccountEditViewModel(
        accountId = accountId,
        analyticSender = analyticSender,
        accounts = accounts,
        institutionRepository = institutions,
        saveAccount = SaveAccountUseCase(accounts, transactions, clock, SequentialIdGenerator()),
        clock = clock,
        asyncTaskUtils = AsyncTaskUtils(analyticSender, AccountEditScreenAnalytic),
    )

    private val state get() = lastViewModel!!.uiState.value
    private var lastViewModel: AccountEditViewModel? = null

    private fun create(accountId: String? = null) = viewModel(accountId).also { lastViewModel = it }

    private fun catalog() {
        institutions.catalog.value = InstitutionCatalog.Available(listOf(ITAU, BRADESCO))
    }

    @Test
    fun `GIVEN a new account WHEN created THEN the form is empty and dated today and not dirty`() {
        create()

        assertTrue(state.loaded)
        assertTrue(state.isNew)
        assertEquals("", state.form.name)
        assertEquals(TEST_TODAY, state.form.openingDate)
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

        viewModel.uiEvent.test {
            viewModel.requestClose()
            assertTrue(state.dirty)
            assertTrue(state.discardConfirmVisible)
            expectNoEvents()

            viewModel.keepEditing()
            assertFalse(state.discardConfirmVisible)
            assertEquals("Carteira", state.form.name)
        }
    }

    @Test
    fun `GIVEN the discard confirmation WHEN discarding THEN the screen closes`() = runTest {
        val viewModel = create()
        viewModel.setName("Carteira")
        viewModel.requestClose()

        viewModel.uiEvent.test {
            viewModel.discard()
            assertEquals(AccountEditUiEvent.Close, awaitItem())
        }
        assertTrue(accounts.stored.isEmpty())
    }

    @Test
    fun `GIVEN an unchanged form WHEN asking to close THEN it closes without asking`() = runTest {
        val viewModel = create()

        viewModel.uiEvent.test {
            viewModel.requestClose()
            assertEquals(AccountEditUiEvent.Close, awaitItem())
        }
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
        viewModel.setBalance(12_345L, negative = true)

        viewModel.uiEvent.test {
            viewModel.save()
            assertEquals(AccountEditUiEvent.Close, awaitItem())
        }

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

        viewModel.uiEvent.test {
            viewModel.save()
            assertEquals(AccountEditUiEvent.Close, awaitItem())
        }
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
    fun `GIVEN untouched name and sigla WHEN choosing an institution THEN both are suggested and editable`() =
        runTest {
            val viewModel = create()
            catalog()

            viewModel.selectInstitution(ITAU.ispb)

            assertEquals("Itaú", state.form.name)
            assertEquals("IT", state.form.sigla)
            assertEquals(ITAU.ispb, state.form.institutionIspb)
            assertEquals("Itaú", state.institutionName)
            assertFalse(state.institutionPickerVisible)

            viewModel.setName("Itaú pessoal")
            viewModel.selectInstitution(BRADESCO.ispb)
            assertEquals("Itaú pessoal", state.form.name)
        }

    @Test
    fun `GIVEN a name already typed WHEN choosing an institution THEN the typed name is kept and the sigla is suggested`() =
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
            assertNull(state.institutionName)
        }

    @Test
    fun `GIVEN the day 1 option WHEN turned on and saved THEN it starts at the first day of the month`() = runTest {
        val viewModel = create()
        viewModel.setName("Corrente")
        viewModel.setSigla("co")
        assertTrue(state.showSettleInstallments)

        viewModel.setSettleInstallments(true)
        viewModel.save()

        assertEquals(LocalDate(2026, 6, 1), accounts.stored.single().settleInstallmentsFrom)
    }

    @Test
    fun `GIVEN the day 1 option on WHEN turned off and saved THEN it is cleared`() = runTest {
        accounts.upsert(testAccount("a", settleInstallmentsFrom = LocalDate(2026, 3, 1)))
        val viewModel = create("a")
        assertTrue(state.form.settleInstallments)

        viewModel.setSettleInstallments(false)
        viewModel.save()

        assertNull(accounts.get("a")!!.settleInstallmentsFrom)
    }

    @Test
    fun `GIVEN the option on WHEN changing to a kind that does not allow it THEN it turns off`() = runTest {
        val viewModel = create()
        viewModel.setSettleInstallments(true)

        viewModel.setKind(AccountKind.CASH)

        assertFalse(state.form.settleInstallments)
        assertFalse(state.showSettleInstallments)
    }

    @Test
    fun `GIVEN a stored account with the option on WHEN its kind does not allow it THEN the switch still shows to turn it off`() =
        runTest {
            accounts.upsert(testAccount("a", kind = AccountKind.CASH, settleInstallmentsFrom = LocalDate(2026, 3, 1)))

            create("a")

            assertTrue(state.showSettleInstallments)
        }
}
