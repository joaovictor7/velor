package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.FakeIdGenerator
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.SeriesDraft
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.Tag
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.OccurrenceEdit
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeTagRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TagSeriesUseCasesTest : BaseTest() {

    private val accounts = FakeFinancialAccountRepository(
        listOf(account("a"), account("card", settleInstallmentsFrom = LocalDate(2026, 1, 1))),
    )
    private val categories = FakeCategoryRepository(
        listOf(Category("food", "Food", "FO", CategoryFlow.EXPENSE, createdAt = NOW, updatedAt = NOW)),
    )
    private val transactions = FakeFinancialTransactionRepository()
    private val seriesRepository = FakeTransactionSeriesRepository(transactions = transactions)
    private val tags = FakeTagRepository(
        listOf("trip", "work", "home").map { Tag(it, it, NOW, NOW) },
    )
    private val clock = FakeFinanceClock(today = TODAY, now = NOW)
    private val ids = FakeIdGenerator()
    private val create = CreateSeriesUseCase(seriesRepository, accounts, categories, clock, ids, tags)
    private val convert = ConvertToSeriesUseCase(
        seriesRepository, transactions, accounts, categories, clock, ids, tags,
    )
    private val edit = EditSeriesOccurrenceUseCase(
        seriesRepository, transactions, accounts, categories, clock, tags,
    )
    private val complete = CompleteMonthlyOccurrencesUseCase(seriesRepository, clock, ids)

    private fun draft(
        kind: SeriesKind,
        tagIds: List<String> = listOf("trip"),
        accountId: String = "a",
        date: LocalDate = LocalDate(2026, 4, 5),
        id: String = "s1",
    ) = SeriesDraft(
        id = id, kind = kind, type = TransactionType.EXPENSE, amountMagnitudeCents = 9_000L,
        date = date, firstSettled = accountId == "a", accountId = accountId, categoryId = "food", tagIds = tagIds,
        installments = 3.takeIf { kind == SeriesKind.INSTALLMENT },
    )

    private suspend fun members() = transactions.getBySeries("s1").sortedBy { it.date }

    private fun template() = seriesRepository.stored.single()

    private suspend fun tagsOfMembers() = members().map { it.tagIds }

    @Test
    fun `GIVEN a tagged series WHEN creating THEN template and occurrences carry the tags`() = runTest {
        create(draft(SeriesKind.MONTHLY))

        assertEquals(listOf("trip"), template().tagIds)
        assertTrue(members().isNotEmpty())
        assertTrue(members().all { it.tagIds == listOf("trip") })
    }

    @Test
    fun `GIVEN a tagged monthly series WHEN more months are generated THEN they inherit the tags`() = runTest {
        create(draft(SeriesKind.MONTHLY))
        val before = members().size

        clock.today = LocalDate(2026, 9, 15)
        complete()

        assertTrue(members().size > before)
        assertTrue(members().all { it.tagIds == listOf("trip") })
    }

    @Test
    fun `GIVEN a tagged entry WHEN converting it into a series THEN every occurrence takes the draft tags`() =
        runTest {
            transactions.upsert(
                transaction("e1", date = LocalDate(2026, 6, 5), categoryId = "food").copy(tagIds = listOf("home")),
            )

            val result = convert("e1", draft(SeriesKind.INSTALLMENT, listOf("trip"), date = LocalDate(2026, 6, 5)))

            assertTrue(result is FinanceResult.Success, result.toString())
            assertEquals(listOf("trip"), template().tagIds)
            assertEquals(List(3) { listOf("trip") }, tagsOfMembers())
        }

    @Test
    fun `GIVEN monthly and yearly series WHEN editing tags THEN the chosen scope is followed`() = runTest {
        listOf(SeriesKind.MONTHLY, SeriesKind.YEARLY).forEach { kind ->
            val id = "s-${kind.name}"
            create(draft(kind, id = id, date = LocalDate(2025, 1, 5)))
            val all = transactions.getBySeries(id).sortedBy { it.date }
            val target = all.first { !it.settled }

            edit(target.id, SeriesScope.THIS_ONLY, OccurrenceEdit(tagIds = listOf("work")))

            val afterOne = transactions.getBySeries(id)
            assertEquals(listOf("work"), afterOne.single { it.id == target.id }.tagIds, kind.name)
            assertTrue(afterOne.filter { it.id != target.id }.all { it.tagIds == listOf("trip") }, kind.name)
            assertEquals(listOf("trip"), seriesRepository.stored.single { it.id == id }.tagIds, kind.name)

            edit(target.id, SeriesScope.THIS_AND_NEXT, OccurrenceEdit(tagIds = listOf("home")))

            val after = transactions.getBySeries(id)
            assertTrue(after.filter { it.date >= target.date }.all { it.tagIds == listOf("home") }, kind.name)
            assertTrue(after.filter { it.date < target.date }.all { it.tagIds == listOf("trip") }, kind.name)
            assertEquals(listOf("home"), seriesRepository.stored.single { it.id == id }.tagIds, kind.name)
        }
    }

    @Test
    fun `GIVEN a monthly series with paid ones WHEN tagging the previous THEN they change and the series does not`() =
        runTest {
            create(draft(SeriesKind.MONTHLY))
            val target = members().first { !it.settled }
            val paid = members().filter { it.date < target.date }
            assertTrue(paid.isNotEmpty() && paid.any { it.settled })

            val result = edit(target.id, SeriesScope.THIS_AND_PREVIOUS, OccurrenceEdit(tagIds = listOf("home")))

            assertTrue(result is FinanceResult.Success, result.toString())
            assertTrue(members().filter { it.date <= target.date }.all { it.tagIds == listOf("home") })
            assertTrue(members().filter { it.date > target.date }.all { it.tagIds == listOf("trip") })
            assertEquals(listOf("trip"), template().tagIds)
        }

    @Test
    fun `GIVEN a monthly series WHEN tagging all THEN paid ones and the series change`() = runTest {
        create(draft(SeriesKind.MONTHLY))
        val target = members().first { !it.settled }

        edit(target.id, SeriesScope.WHOLE_SERIES, OccurrenceEdit(tagIds = listOf("home")))

        assertTrue(members().all { it.tagIds == listOf("home") })
        assertEquals(listOf("home"), template().tagIds)
    }

    @Test
    fun `GIVEN a purchase with paid and statement installments WHEN tagging the middle THEN the scope is followed`() =
        runTest {
            val expected = mapOf(
                SeriesScope.THIS_ONLY to listOf("trip", "work", "trip"),
                SeriesScope.THIS_AND_PREVIOUS to listOf("work", "work", "trip"),
                SeriesScope.THIS_AND_NEXT to listOf("trip", "work", "work"),
                SeriesScope.WHOLE_SERIES to listOf("work", "work", "work"),
            )
            listOf("a", "card").forEach { accountId ->
                expected.forEach { (scope, tagIds) ->
                    val id = "p-$accountId-${scope.name}"
                    create(draft(SeriesKind.INSTALLMENT, id = id, accountId = accountId))
                    val middle = transactions.getBySeries(id).sortedBy { it.date }[1]

                    val result = edit(middle.id, scope, OccurrenceEdit(tagIds = listOf("work")))

                    assertTrue(result is FinanceResult.Success, "$id $result")
                    val after = transactions.getBySeries(id).sortedBy { it.date }.map { it.tagIds.single() }
                    assertEquals(tagIds, after, id)
                }
            }
        }

    @Test
    fun `GIVEN a fully paid purchase WHEN editing tags from here THEN they are saved and the amount stays`() =
        runTest {
            clock.today = LocalDate(2026, 12, 15)
            create(draft(SeriesKind.INSTALLMENT, accountId = "card"))
            val first = members().first()

            val tagged = edit(first.id, SeriesScope.THIS_AND_NEXT, OccurrenceEdit(tagIds = listOf("work")))

            assertTrue(tagged is FinanceResult.Success, tagged.toString())
            assertEquals(List(3) { listOf("work") }, tagsOfMembers())

            val amounts = members().map { it.amountCents }
            val both = edit(
                first.id, SeriesScope.THIS_AND_NEXT, OccurrenceEdit(tagIds = listOf("home"), amountCents = -1L),
            )

            assertTrue(both is FinanceResult.Success, both.toString())
            assertEquals(List(3) { listOf("home") }, tagsOfMembers())
            assertEquals(amounts, members().map { it.amountCents })
        }

    @Test
    fun `GIVEN a purchase WHEN editing tags and description of one THEN both stay in it`() = runTest {
        create(draft(SeriesKind.INSTALLMENT))
        val last = members().last()

        edit(last.id, SeriesScope.THIS_ONLY, OccurrenceEdit(tagIds = listOf("work"), description = "New"))

        assertEquals(listOf(listOf("trip"), listOf("trip"), listOf("work")), tagsOfMembers())
        assertEquals(listOf("", "", "New"), members().map { it.description })
        assertEquals(listOf("trip"), template().tagIds)
    }

    @Test
    fun `GIVEN a deleted tag on a series WHEN editing the tags THEN the hidden id survives`() = runTest {
        create(draft(SeriesKind.INSTALLMENT))
        tags.delete("trip", NOW)

        edit(members().last().id, SeriesScope.WHOLE_SERIES, OccurrenceEdit(tagIds = listOf("work")))

        assertEquals(List(3) { listOf("work", "trip") }, tagsOfMembers())
        assertEquals(listOf("work", "trip"), template().tagIds)
    }
}
