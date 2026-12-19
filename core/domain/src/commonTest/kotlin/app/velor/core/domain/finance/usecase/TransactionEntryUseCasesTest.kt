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
import app.velor.core.domain.finance.rule.defaultEntryAccountId
import app.velor.core.domain.finance.rule.resolveCategory
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import kotlinx.coroutines.Dispatchers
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
    private val save = SaveTransactionUseCase(transactions, accounts, categories, clock)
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
        assertEquals(TODAY, expense.settledOn)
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
        val stored = transaction("t1", accountId = "old", categoryId = "food", settledOn = TODAY)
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
        transactions.upsert(transaction("t1", categoryId = "gone", settledOn = TODAY))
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
        val defaults = GetDefaultEntryAccountUseCase(accounts, transactions, Dispatchers.Unconfined)
        assertEquals("b", defaults())
    }
}
