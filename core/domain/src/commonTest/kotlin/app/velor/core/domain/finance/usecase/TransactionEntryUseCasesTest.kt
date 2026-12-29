package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.DefaultCategory
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.TransactionDraft
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.defaultEntryAccountId
import app.velor.core.domain.finance.rule.resolveCategory
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeTagRepository
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.plus
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class TransactionEntryUseCasesTest {

    private val accounts = FakeFinancialAccountRepository(
        listOf(account("a"), account("b"), account("old", archived = true)),
    )
    private val categories = FakeCategoryRepository(
        listOf(
            Category("food", "Food", "FO", CategoryFlow.EXPENSE, createdAt = NOW, updatedAt = NOW),
            Category("pay", "Pay", "PA", CategoryFlow.INCOME, createdAt = NOW, updatedAt = NOW),
        ),
    )
    private val transactions = FakeFinancialTransactionRepository()
    private val clock = FakeFinanceClock(today = TODAY, now = NOW)
    private val save = SaveTransactionUseCase(transactions, accounts, categories, clock, tags = FakeTagRepository())
    private val undo = UndoSaveTransactionUseCase(transactions, clock)

    private fun draft(
        type: TransactionType = TransactionType.EXPENSE,
        accountId: String = "a",
        counter: String? = null,
        categoryId: String? = "food",
        settled: Boolean = true,
        date: kotlinx.datetime.LocalDate = TODAY,
        creating: Boolean = true,
        id: String = "t1",
        excluded: Boolean = false,
    ) = TransactionDraft(
        id = id,
        type = type,
        amountMagnitudeCents = 2_500L,
        date = date,
        settled = settled,
        accountId = accountId,
        counterAccountId = counter,
        categoryId = categoryId,
        description = " lunch ",
        excludedFromTotals = excluded,
        creating = creating,
    )

    @Test
    fun `GIVEN each type WHEN saved THEN the sign follows the type and the transfer has no category`() = runTest {
        val expense = save(draft()).getOrNull()!!.transaction
        val income = save(draft(TransactionType.INCOME, categoryId = "pay", id = "t2")).getOrNull()!!.transaction
        val transfer = save(draft(TransactionType.TRANSFER, counter = "b", id = "t3")).getOrNull()!!.transaction

        assertEquals(-2_500L, expense.amountCents)
        assertEquals(2_500L, income.amountCents)
        assertEquals(-2_500L, transfer.amountCents)
        assertNull(transfer.categoryId)
        assertEquals("lunch", expense.description)
        assertEquals(TODAY, expense.date)
        assertTrue(expense.settled)
        assertEquals(3, transactions.stored.size)
    }

    @Test
    fun `GIVEN invalid drafts WHEN saved THEN nothing is written and the error says why`() = runTest {
        val results = listOf(
            save(draft(accountId = "old")).errorOrNull(),
            save(draft(categoryId = "pay")).errorOrNull(),
            save(draft(settled = true, date = TODAY.plus(1, DateTimeUnit.DAY))).errorOrNull(),
            save(draft(TransactionType.TRANSFER, counter = "a")).errorOrNull(),
            save(draft(creating = false, id = "missing")).errorOrNull(),
        )

        assertEquals(
            listOf(
                FinanceError.AccountNotFound,
                FinanceError.CategoryNotFound,
                FinanceError.FutureSettlement,
                FinanceError.SameAccount,
                FinanceError.TransactionNotFound,
            ),
            results,
        )
        assertTrue(transactions.stored.isEmpty())
    }

    @Test
    fun `GIVEN a stored entry WHEN edited THEN createdAt and archived account stay and undo restores it`() = runTest {
        val stored = transaction("t1", accountId = "old", categoryId = "food", settled = true)
        transactions.upsert(stored)

        val saved = save(draft(accountId = "old", creating = false)).getOrNull()!!

        assertEquals(stored.createdAt, saved.transaction.createdAt)
        assertEquals(-2_500L, transactions.get("t1")!!.amountCents)
        undo(saved)
        assertEquals(stored.amountCents, transactions.get("t1")!!.amountCents)
    }

    private suspend fun storeDeletedCategoryEntry() {
        categories.upsert(Category("gone", "Gone", "GO", CategoryFlow.EXPENSE, createdAt = NOW, updatedAt = NOW))
        categories.upsert(
            Category(
                id = "other",
                name = "Outros",
                sigla = "OU",
                flow = CategoryFlow.EXPENSE,
                systemKey = DefaultCategory.OTHER_EXPENSE.key,
                createdAt = NOW,
                updatedAt = NOW,
            ),
        )
        transactions.upsert(transaction("t1", categoryId = "gone", settled = true))
        categories.delete("gone", NOW)
    }

    @Test
    fun `GIVEN an entry of a deleted category WHEN saved with the Outros shown THEN the original category stays`() =
        runTest {
            storeDeletedCategoryEntry()

            val saved = save(draft(categoryId = "other", creating = false)).getOrNull()!!

            assertEquals("gone", saved.transaction.categoryId)
            assertEquals("gone", transactions.stored.single().categoryId)
            categories.restore("gone", NOW)
            assertEquals("gone", resolveCategory(transactions.stored.single(), categories.stored)?.id)
        }

    @Test
    fun `GIVEN an entry of a deleted category WHEN another category is chosen THEN the choice is written`() = runTest {
        storeDeletedCategoryEntry()

        val saved = save(draft(categoryId = "food", creating = false)).getOrNull()!!

        assertEquals("food", saved.transaction.categoryId)
    }

    @Test
    fun `GIVEN a created entry WHEN undone THEN it is deleted and series and adjustments are not editable`() = runTest {
        val saved = save(draft()).getOrNull()!!
        undo(saved)
        transactions.upsert(transaction("s1", seriesId = "s", occurrenceMonth = kotlinx.datetime.YearMonth(2026, 6)))

        assertTrue("t1" in transactions.deletedIds)
        assertEquals(
            FinanceError.NotEditableTransaction,
            save(draft(creating = false, id = "s1")).errorOrNull(),
        )
        assertEquals(
            FinanceError.NotEditableTransaction,
            save(draft(TransactionType.ADJUSTMENT, id = "x")).errorOrNull(),
        )
    }

    @Test
    fun `GIVEN transactions WHEN choosing the default account THEN the last used wins while it is active`() = runTest {
        val list = listOf(account("a"), account("b"), account("c", archived = true))

        assertEquals("b", defaultEntryAccountId(list, "b"))
        assertEquals("a", defaultEntryAccountId(list, "c"))
        assertEquals("a", defaultEntryAccountId(list, null))

        transactions.upsert(transaction("t1", accountId = "b"))
        val defaults = GetDefaultEntryAccountUseCase(accounts, transactions)
        assertEquals("b", defaults())
    }

    @Test
    fun `GIVEN adjustments and series entries WHEN choosing the default account THEN only plain entries count`() =
        runTest {
            transactions.upsert(transaction("t1", accountId = "b"))
            transactions.upsert(transaction("adj", type = TransactionType.ADJUSTMENT, accountId = "a", categoryId = null))
            transactions.upsert(transaction("ser", accountId = "a", seriesId = "s"))
            val defaults = GetDefaultEntryAccountUseCase(accounts, transactions)
            assertEquals("b", defaults())

            val onlyArchived = FakeFinancialTransactionRepository(listOf(transaction("o", accountId = "old")))
            assertEquals("a", GetDefaultEntryAccountUseCase(accounts, onlyArchived)())
        }

    @Test
    fun `GIVEN a transfer between an active and an archived account WHEN inverted THEN it is saved`() = runTest {
        transactions.upsert(
            transaction("x", type = TransactionType.TRANSFER, accountId = "a", counterAccountId = "old", categoryId = null),
        )

        val result = save(draft(TransactionType.TRANSFER, accountId = "old", counter = "a", id = "x", creating = false))

        assertIs<FinanceResult.Success<*>>(result)
        assertEquals("old", transactions.get("x")!!.accountId)
        assertEquals(FinanceError.AccountNotFound, save(draft(accountId = "old", id = "y")).errorOrNull())
    }

    @Test
    fun `GIVEN an account in another currency WHEN an entry is created THEN it takes the currency of the account`() =
        runTest {
            accounts.upsert(account("usd").copy(currency = "USD"))

            val created = save(draft(accountId = "usd")).getOrNull()!!.transaction

            assertEquals("USD", created.currency)
        }

    @Test
    fun `GIVEN entries WHEN saved THEN each keeps the date of the form and is paid`() = runTest {
        val old = TODAY.plus(-5, DateTimeUnit.DAY)
        val older = TODAY.plus(-7, DateTimeUnit.DAY)
        transactions.upsert(transaction("pending", date = old, settled = false))
        transactions.upsert(transaction("same", date = old, settled = true))
        transactions.upsert(transaction("apart", date = old, settled = true))

        save(draft(id = "pending", creating = false, date = old))
        save(draft(id = "same", creating = false, date = older))
        save(draft(id = "apart", creating = false, date = older))
        val created = save(draft(id = "new", date = old)).getOrNull()!!.transaction

        assertEquals(old, transactions.get("pending")!!.date)
        assertEquals(older, transactions.get("same")!!.date)
        assertEquals(older, transactions.get("apart")!!.date)
        assertEquals(old, created.date)
        assertTrue(listOf("pending", "same", "apart").all { transactions.get(it)!!.settled })
        assertTrue(created.settled)
        assertTrue(Ledger(listOf(account("a")), listOf(transactions.get("pending")!!), TODAY).toResolve().isEmpty())
    }

    @Test
    fun `GIVEN a draft that is outside the totals WHEN saved THEN the flag is written`() = runTest {
        val created = save(draft(excluded = true)).getOrNull()!!.transaction

        assertTrue(created.excludedFromTotals)
    }
}
