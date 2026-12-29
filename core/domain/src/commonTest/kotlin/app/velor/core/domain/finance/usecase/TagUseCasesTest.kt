package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.FakeIdGenerator
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.model.TagDraft
import app.velor.core.domain.finance.model.TransactionDraft
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeTagRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.hours

private fun tag(id: String, name: String) = Tag(id, name, NOW, NOW)

class TagUseCasesTest : BaseTest() {

    private val accounts = FakeFinancialAccountRepository(listOf(account("a"), account("b")))
    private val categories = FakeCategoryRepository(
        listOf(Category("food", "Food", "FO", CategoryFlow.EXPENSE, createdAt = NOW, updatedAt = NOW)),
    )
    private val clock = FakeFinanceClock(today = TODAY, now = NOW)
    private val tags = FakeTagRepository(listOf(tag("trip", "Viagem França"), tag("work", "Trabalho")))
    private val transactions = FakeFinancialTransactionRepository(
        listOf(transaction("t1", categoryId = "food").copy(tagIds = listOf("trip"))),
    )
    private val save = SaveTagUseCase(tags, clock, FakeIdGenerator())
    private val delete = DeleteTagUseCase(tags, clock)
    private val restore = RestoreTagUseCase(tags, clock)
    private val usage = GetTagUsageUseCase(transactions)
    private val observe = ObserveTagsUseCase(tags)
    private val saveTransaction = SaveTransactionUseCase(transactions, accounts, categories, clock, tags)

    private fun <T> FinanceResult<T>.value() = (this as FinanceResult.Success).value

    private fun FinanceResult<*>.error() = (this as FinanceResult.Failure).error

    private fun draft(
        id: String = "new",
        tagIds: List<String>,
        type: TransactionType = TransactionType.EXPENSE,
        creating: Boolean = true,
    ) = TransactionDraft(
        id = id,
        type = type,
        amountMagnitudeCents = 1_000L,
        date = TODAY,
        settled = false,
        accountId = "a",
        counterAccountId = "b".takeIf { type == TransactionType.TRANSFER },
        categoryId = "food".takeIf { type == TransactionType.EXPENSE },
        tagIds = tagIds,
        creating = creating,
    )

    @Test
    fun `GIVEN a name with spaces WHEN validated THEN it is trimmed and empty or long names are refused`() {
        assertEquals("Trip", tag("x", "  Trip  ").validated().value().name)
        assertEquals(FinanceError.InvalidName, tag("x", "   ").validated().error())
        assertEquals(FinanceError.InvalidName, tag("x", "a".repeat(41)).validated().error())
        assertEquals("a".repeat(40), tag("x", "a".repeat(40)).validated().value().name)
    }

    @Test
    fun `GIVEN tag ids on an entry WHEN validated THEN only expense and income take up to twenty distinct ones`() {
        val expense = transaction("x")

        assertTrue(expense.copy(tagIds = (1..20).map { "$it" }).validated() is FinanceResult.Success)
        assertEquals(FinanceError.TooManyTags, expense.copy(tagIds = (1..21).map { "$it" }).validated().error())
        assertEquals(FinanceError.DuplicateTag, expense.copy(tagIds = listOf("1", "1")).validated().error())
        val transfer = transaction(
            "y", type = TransactionType.TRANSFER, counterAccountId = "b",
        ).copy(tagIds = listOf("1"))
        assertEquals(FinanceError.UnexpectedTags, transfer.validated().error())
    }

    @Test
    fun `GIVEN an existing name WHEN saving another with other case and accents THEN it is refused`() = runTest {
        assertEquals(FinanceError.DuplicateTagName, save(TagDraft(name = "  viagem franca ")).error())
        assertEquals(2, tags.stored.size)

        val created = save(TagDraft(name = "Casa")).value()

        assertEquals("Casa", created.name)
        assertEquals(3, tags.stored.size)
    }

    @Test
    fun `GIVEN a tag WHEN renaming it THEN id and creation stay and its own name is not a duplicate`() = runTest {
        clock.now = NOW + 1.hours

        val renamed = save(TagDraft(id = "trip", name = "VIAGEM FRANÇA")).value()

        assertEquals("trip", renamed.id)
        assertEquals(NOW, renamed.createdAt)
        assertEquals(NOW + 1.hours, renamed.updatedAt)
        assertEquals(FinanceError.DuplicateTagName, save(TagDraft(id = "trip", name = "trabalho")).error())
        assertEquals(FinanceError.TagNotFound, save(TagDraft(id = "gone", name = "X")).error())
    }

    @Test
    fun `GIVEN a used tag WHEN deleting and restoring it THEN the entries keep the link`() = runTest {
        assertEquals(1, usage("trip"))

        assertTrue(delete("trip"))

        assertEquals(listOf("work"), observe().first().map { it.id })
        assertEquals(listOf("trip"), transactions.get("t1")?.tagIds)
        assertFalse(delete("trip"))

        restore("trip")

        assertEquals(listOf("work", "trip"), observe().first().map { it.id })
        assertEquals(1, usage("trip"))
    }

    @Test
    fun `GIVEN tags WHEN observing THEN they are ordered by name ignoring case and accents`() = runTest {
        save(TagDraft(name = "águas"))
        save(TagDraft(name = "Bolo"))

        assertEquals(listOf("águas", "Bolo", "Trabalho", "Viagem França"), observe().first().map { it.name })
    }

    @Test
    fun `GIVEN a deleted tag on an entry WHEN saving it again THEN the hidden id is kept after the chosen ones`() =
        runTest {
            delete("trip")

            saveTransaction(draft(id = "t1", tagIds = listOf("work"), creating = false)).value()

            assertEquals(listOf("work", "trip"), transactions.get("t1")?.tagIds)
        }

    @Test
    fun `GIVEN twenty chosen tags WHEN there is a hidden one THEN the hidden one gives up its place`() = runTest {
        (1..20).forEach { tags.upsert(tag("n$it", "n$it")) }
        delete("trip")

        saveTransaction(draft(id = "t1", tagIds = (1..20).map { "n$it" }, creating = false)).value()

        assertEquals((1..20).map { "n$it" }, transactions.get("t1")?.tagIds)
    }

    @Test
    fun `GIVEN a new draft with a deleted tag WHEN saving THEN the hidden id is not written`() = runTest {
        delete("trip")

        saveTransaction(draft(tagIds = listOf("trip", "work"))).value()

        assertEquals(listOf("work"), transactions.get("new")?.tagIds)
    }

    @Test
    fun `GIVEN a tagged entry WHEN it turns into a transfer THEN the tags are dropped`() = runTest {
        delete("trip")

        saveTransaction(draft(id = "t1", tagIds = emptyList(), type = TransactionType.TRANSFER, creating = false))
            .value()

        assertEquals(emptyList(), transactions.get("t1")?.tagIds)
    }
}
