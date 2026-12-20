package app.velor.feature.transactions.domain.quickentry

import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class GetQuickEntryContextUseCaseTest : BaseTest() {
    private val accounts = FakeFinancialAccountRepository(QE_ACCOUNTS)
    private val categories = FakeCategoryRepository(QE_CATEGORIES)
    private val transactions = FakeFinancialTransactionRepository(
        listOf(
            qeTransaction("t1", "Ração Premium", "pets", accountId = "in"),
            qeTransaction("t2", "Ajuste", null, type = TransactionType.ADJUSTMENT),
        ),
    )
    private val clock = FakeFinanceClock(today = LocalDate(2026, 6, 15))
    private val useCase = GetQuickEntryContextUseCase(
        accounts,
        categories,
        transactions,
        clock,
        Dispatchers.Unconfined,
    )

    @Test
    fun contextHasUsableAccountsCategoriesAndToday() = runTest {
        val context = useCase().first()
        assertEquals(LocalDate(2026, 6, 15), context.today)
        assertEquals(listOf("nu", "in", "bb", "po", "dn", "c6").sorted(), context.accounts.map { it.id }.sorted())
        assertEquals(QE_CATEGORIES.size, context.categories.size)
    }

    @Test
    fun historyFollowsNewTransactionsAndTheDate() = runTest {
        assertNull(interpretQuickEntry("cachorro 10", useCase().first())?.categoryId)
        transactions.upsert(qeTransaction("t3", "Cachorro", "pets", accountId = "po"))
        clock.today = LocalDate(2026, 6, 16)
        val context = useCase().first()
        assertEquals(LocalDate(2026, 6, 16), context.today)
        assertEquals("pets", interpretQuickEntry("cachorro 10", context)?.categoryId?.value)
    }

    @Test
    fun deletedCategoryNoLongerLearnsAndAnArchivedAccountIsNotOffered() = runTest {
        categories.delete("pets", clock.now())
        val context = useCase().first()
        assertNull(interpretQuickEntry("ração premium 10", context)?.categoryId)
        assertEquals(false, context.accounts.any { it.id == "ar" })
    }
}
