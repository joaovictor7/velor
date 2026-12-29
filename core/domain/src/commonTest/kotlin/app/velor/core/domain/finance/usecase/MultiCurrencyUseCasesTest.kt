package app.velor.core.domain.finance.usecase

import app.cash.turbine.test
import app.velor.core.domain.finance.FakeIdGenerator
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.AccountDraft
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.SeriesDraft
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionDraft
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.OccurrenceEdit
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.series
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeLedgerReadingRepository
import app.velor.core.testing.finance.FakePrincipalCurrencyRepository
import app.velor.core.testing.finance.FakeTagRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MultiCurrencyUseCasesTest : BaseTest() {

    private val transactions = FakeFinancialTransactionRepository()
    private val seriesRepository = FakeTransactionSeriesRepository(transactions = transactions)
    private val accounts = FakeFinancialAccountRepository(
        listOf(account("a"), account("b"), account("u", currency = "USD")),
        transactions,
        seriesRepository,
    )
    private val categories = FakeCategoryRepository(
        listOf(Category("food", "Food", "FO", CategoryFlow.EXPENSE, createdAt = NOW, updatedAt = NOW)),
    )
    private val clock = FakeFinanceClock(today = TODAY, now = NOW)
    private val saveAccount = SaveAccountUseCase(accounts, transactions, clock, FakeIdGenerator())
    private val saveTransaction = SaveTransactionUseCase(
        transactions, accounts, categories, clock, tags = FakeTagRepository(),
    )
    private val createSeries = CreateSeriesUseCase(
        seriesRepository, accounts, categories, clock, FakeIdGenerator(), tags = FakeTagRepository(),
    )
    private val editSeries = EditSeriesOccurrenceUseCase(
        seriesRepository, transactions, accounts, categories, clock, tags = FakeTagRepository(),
    )

    private fun accountDraft(id: String? = null, currency: String? = null, creating: Boolean = id == null) =
        AccountDraft(
            id = id,
            name = "Wallet",
            sigla = "wa",
            kind = AccountKind.CHECKING,
            currency = currency,
            openingBalanceCents = 0L,
            openingDate = LocalDate(2026, 1, 1),
            includeInTotal = true,
            institutionIspb = null,
            creating = creating,
        )

    private fun transferDraft(
        counter: String = "u",
        counterAmount: Long? = 700L,
        id: String = "t1",
        creating: Boolean = true,
    ) = TransactionDraft(
        id = id,
        type = TransactionType.TRANSFER,
        amountMagnitudeCents = 3_000L,
        date = TODAY,
        settled = true,
        accountId = "a",
        counterAccountId = counter,
        counterAmountMagnitudeCents = counterAmount,
        creating = creating,
    )

    private fun expenseDraft(accountId: String, id: String = "e1", creating: Boolean = true) = TransactionDraft(
        id = id,
        type = TransactionType.EXPENSE,
        amountMagnitudeCents = 1_000L,
        date = TODAY,
        settled = true,
        accountId = accountId,
        categoryId = "food",
        creating = creating,
    )

    private suspend fun lockWithTransaction(accountId: String = "b") {
        transactions.upsert(transaction("x1", accountId = accountId, settled = true))
    }

    @Test
    fun `GIVEN a new account WHEN saving with a supported currency THEN it is created in it`() = runTest {
        saveAccount(accountDraft(currency = "EUR"))

        assertEquals("EUR", accounts.stored.last().currency)
    }

    @Test
    fun `GIVEN a new account without a currency WHEN saving THEN it is created in the default one`() = runTest {
        saveAccount(accountDraft())

        assertEquals("BRL", accounts.stored.last().currency)
    }

    @Test
    fun `GIVEN an unsupported currency WHEN creating an account THEN it is refused without writing`() = runTest {
        val result = saveAccount(accountDraft(currency = "JPY"))

        assertEquals(FinanceError.InvalidCurrency, result.errorOrNull())
        assertEquals(3, accounts.stored.size)
    }

    @Test
    fun `GIVEN an account without records WHEN changing its currency THEN the change is saved`() = runTest {
        val result = saveAccount(accountDraft(id = "b", currency = "GBP"))

        assertNull(result.errorOrNull())
        assertEquals("GBP", accounts.get("b")?.currency)
    }

    @Test
    fun `GIVEN an account with a transaction WHEN changing its currency THEN it is locked`() = runTest {
        lockWithTransaction()

        val result = saveAccount(accountDraft(id = "b", currency = "GBP"))

        assertEquals(FinanceError.CurrencyLocked, result.errorOrNull())
        assertEquals("BRL", accounts.get("b")?.currency)
    }

    @Test
    fun `GIVEN an account whose only transaction was deleted WHEN changing its currency THEN it is still locked`() =
        runTest {
            lockWithTransaction()
            transactions.delete("x1", NOW)

            val result = saveAccount(accountDraft(id = "b", currency = "GBP"))
            assertEquals(FinanceError.CurrencyLocked, result.errorOrNull())
        }

    @Test
    fun `GIVEN an account that is only the destination of a transfer WHEN changing its currency THEN it is locked`() =
        runTest {
            transactions.upsert(
                transaction(
                    "tr",
                    type = TransactionType.TRANSFER,
                    accountId = "a",
                    counterAccountId = "b",
                    amountCents = -500L,
                ),
            )

            val result = saveAccount(accountDraft(id = "b", currency = "GBP"))
            assertEquals(FinanceError.CurrencyLocked, result.errorOrNull())
        }

    @Test
    fun `GIVEN an account with only a series WHEN changing its currency THEN it is locked`() = runTest {
        val onlySeries = FakeTransactionSeriesRepository(listOf(series("s9", accountId = "b")))
        val repository = FakeFinancialAccountRepository(listOf(account("b")), series = onlySeries)
        val save = SaveAccountUseCase(repository, transactions, clock, FakeIdGenerator())

        assertEquals(FinanceError.CurrencyLocked, save(accountDraft(id = "b", currency = "GBP")).errorOrNull())
    }

    @Test
    fun `GIVEN an account with records WHEN saving with the same or no currency THEN other fields still save`() =
        runTest {
            lockWithTransaction()

            assertNull(saveAccount(accountDraft(id = "b", currency = "BRL")).errorOrNull())
            assertNull(saveAccount(accountDraft(id = "b")).errorOrNull())
            assertEquals("Wallet", accounts.get("b")?.name)
        }

    @Test
    fun `GIVEN a stored account with an unknown currency WHEN editing it unchanged THEN it is kept`() = runTest {
        val future = FakeFinancialAccountRepository(listOf(account("z", currency = "XYZ")), transactions)
        transactions.upsert(transaction("x2", accountId = "z", settled = true))
        val save = SaveAccountUseCase(future, transactions, clock, FakeIdGenerator())

        assertNull(save(accountDraft(id = "z")).errorOrNull())
        assertEquals("XYZ", future.get("z")?.currency)
        assertEquals(FinanceError.InvalidCurrency, save(accountDraft(id = "z", currency = "JPY")).errorOrNull())
    }

    @Test
    fun `GIVEN a transfer between currencies WHEN saving with the destination amount THEN both amounts are stored`() =
        runTest {
            val saved = saveTransaction(transferDraft()).getOrNull()!!.transaction

            assertEquals(-3_000L, saved.amountCents)
            assertEquals(700L, saved.counterAmountCents)
            assertEquals("BRL", saved.currency)
            assertEquals(saved, transactions.get("t1"))
        }

    @Test
    fun `GIVEN a transfer between currencies WHEN the destination amount is missing or zero THEN it fails`() = runTest {
        val missing = saveTransaction(transferDraft(counterAmount = null))
        val zero = saveTransaction(transferDraft(counterAmount = 0L))
        assertEquals(FinanceError.MissingCounterAmount, missing.errorOrNull())
        assertEquals(FinanceError.InvalidCounterAmount, zero.errorOrNull())
        assertEquals(0, transactions.stored.size)
    }

    @Test
    fun `GIVEN a transfer within one currency WHEN a destination amount comes THEN it fails`() = runTest {
        assertEquals(FinanceError.UnexpectedCounterAmount, saveTransaction(transferDraft("b", 700L)).errorOrNull())
        assertNull(saveTransaction(transferDraft("b", null)).errorOrNull())
        assertNull(transactions.get("t1")?.counterAmountCents)
    }

    @Test
    fun `GIVEN an expense WHEN a destination amount comes THEN it fails`() = runTest {
        val result = saveTransaction(expenseDraft("a").copy(counterAmountMagnitudeCents = 100L))

        assertEquals(FinanceError.UnexpectedCounterAmount, result.errorOrNull())
        assertNull(transactions.get("e1"))
    }

    @Test
    fun `GIVEN a stored transfer WHEN editing its destination amount THEN the new amount replaces it`() = runTest {
        saveTransaction(transferDraft())

        val edited = saveTransaction(transferDraft(counterAmount = 900L, creating = false)).getOrNull()!!

        assertEquals(900L, edited.transaction.counterAmountCents)
        assertEquals(700L, edited.previous?.counterAmountCents)
    }

    @Test
    fun `GIVEN a stored transfer WHEN moving it to the same currency THEN the destination amount must go`() =
        runTest {
            saveTransaction(transferDraft())

            assertEquals(
                FinanceError.UnexpectedCounterAmount,
                saveTransaction(transferDraft("b", 700L, creating = false)).errorOrNull(),
            )
            val moved = saveTransaction(transferDraft("b", null, creating = false)).getOrNull()!!.transaction
            assertNull(moved.counterAmountCents)
        }

    @Test
    fun `GIVEN a stored entry WHEN moving it to another currency THEN it takes that currency`() = runTest {
        saveTransaction(expenseDraft("a"))

        val moved = saveTransaction(expenseDraft("u", creating = false)).getOrNull()!!.transaction

        assertEquals("USD", moved.currency)
        assertEquals(-1_000L, moved.amountCents)
    }

    @Test
    fun `GIVEN a duplicated transfer WHEN saving it as new THEN the same rules apply to the copy`() = runTest {
        saveTransaction(transferDraft())

        val copy = saveTransaction(transferDraft(id = "t2")).getOrNull()!!.transaction
        val broken = saveTransaction(transferDraft(id = "t3", counterAmount = null))

        assertEquals(700L, copy.counterAmountCents)
        assertEquals(FinanceError.MissingCounterAmount, broken.errorOrNull())
    }

    @Test
    fun `GIVEN a series on a foreign account WHEN creating it THEN the series and its rows use that currency`() =
        runTest {
            createSeries(
                SeriesDraft(
                    id = "s2", kind = SeriesKind.MONTHLY, type = TransactionType.EXPENSE, amountMagnitudeCents = 800L,
                    date = LocalDate(2026, 6, 5), firstSettled = false, accountId = "u", categoryId = "food",
                ),
            )

            assertEquals("USD", seriesRepository.get("s2")?.currency)
            assertEquals(setOf("USD"), transactions.getBySeries("s2").map { it.currency }.toSet())
        }

    @Test
    fun `GIVEN a series WHEN moving an occurrence to an account of another currency THEN it is refused`() = runTest {
        createSeries(
            SeriesDraft(
                id = "s3", kind = SeriesKind.MONTHLY, type = TransactionType.EXPENSE, amountMagnitudeCents = 800L,
                date = LocalDate(2026, 6, 5), firstSettled = false, accountId = "a", categoryId = "food",
            ),
        )
        val target = "s3@2026-06"

        val refused = editSeries(target, SeriesScope.THIS_AND_NEXT, OccurrenceEdit(accountId = "u"))
        val allowed = editSeries(target, SeriesScope.THIS_AND_NEXT, OccurrenceEdit(accountId = "b"))

        assertEquals(FinanceError.CurrencyMismatch, refused.errorOrNull())
        assertNull(allowed.errorOrNull())
    }

    @Test
    fun `GIVEN a principal currency WHEN observing the ledger THEN it carries it and follows the changes`() = runTest {
        val principal = FakePrincipalCurrencyRepository()
        val observe = ObserveLedgerUseCase(
            readings = FakeLedgerReadingRepository(accounts, transactions),
            clock = clock,
            dispatcher = Dispatchers.Unconfined,
            principalCurrency = principal.observe(),
        )

        observe().test {
            assertEquals("BRL", awaitItem().principalCurrency)
            principal.set("USD")
            assertEquals("USD", awaitItem().principalCurrency)
            cancelAndIgnoreRemainingEvents()
        }
        val withoutPreference = ObserveLedgerUseCase(
            FakeLedgerReadingRepository(accounts, transactions),
            clock,
            Dispatchers.Unconfined,
        )
        assertEquals("BRL", withoutPreference().first().principalCurrency)
    }
}
