package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.FakeIdGenerator
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.AccountDraft
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.SeriesDraft
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionStatus
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.OccurrenceEdit
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.transaction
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
import kotlin.test.assertIs
import kotlin.test.assertTrue

class NextStatementUseCasesTest {

    private val accounts = FakeFinancialAccountRepository(
        listOf(
            account("a", settleInstallmentsFrom = LocalDate(2026, 1, 1), statementClosingDay = 20),
            account("plain"),
            account("late", settleInstallmentsFrom = LocalDate(2026, 7, 1), statementClosingDay = 20),
            account("old", settleInstallmentsFrom = LocalDate(2026, 1, 1), statementClosingDay = 31),
            account("target", settleInstallmentsFrom = LocalDate(2026, 1, 1), statementClosingDay = 20),
        ),
    )
    private val categories = FakeCategoryRepository(
        listOf(Category("food", "Food", "FO", CategoryFlow.EXPENSE, createdAt = NOW, updatedAt = NOW)),
    )
    private val transactions = FakeFinancialTransactionRepository()
    private val seriesRepository = FakeTransactionSeriesRepository(transactions = transactions)
    private val clock = FakeFinanceClock(today = TODAY, now = NOW)
    private val ids = FakeIdGenerator()
    private val create = CreateSeriesUseCase(
        seriesRepository, accounts, categories, clock, ids, tags = FakeTagRepository(),
    )
    private val convert = ConvertToSeriesUseCase(
        seriesRepository, transactions, accounts, categories, clock, ids, tags = FakeTagRepository(),
    )
    private val edit = EditSeriesOccurrenceUseCase(
        seriesRepository, transactions, accounts, categories, clock, tags = FakeTagRepository(),
    )
    private val delete = DeleteSeriesOccurrenceUseCase(seriesRepository, transactions, accounts, clock)
    private val save = SaveAccountUseCase(accounts, transactions, clock, ids)

    private fun purchase(
        date: LocalDate,
        accountId: String = "a",
        count: Int = 3,
        nextStatement: Boolean = true,
        firstSettled: Boolean = false,
    ) = SeriesDraft(
        id = "s1",
        kind = SeriesKind.INSTALLMENT,
        type = TransactionType.EXPENSE,
        amountMagnitudeCents = 30_000L,
        installments = count,
        date = date,
        firstSettled = firstSettled,
        afterStatementClosing = nextStatement,
        accountId = accountId,
        categoryId = "food",
    )

    private fun parcels() = transactions.stored.sortedBy { it.installmentNumber }

    @Test
    fun `GIVEN a purchase on the next statement WHEN creating THEN dates stay and every installment is marked`() =
        runTest {
            create(purchase(LocalDate(2026, 6, 10), firstSettled = true))

            assertEquals(
                listOf(LocalDate(2026, 6, 10), LocalDate(2026, 7, 10), LocalDate(2026, 8, 10)),
                parcels().map { it.date },
            )
            assertTrue(parcels().all { it.onNextStatement })
            assertEquals(listOf(true, false, false), parcels().map { it.settled })
            val ledger = Ledger(accounts.stored, transactions.stored, TODAY)
            assertEquals(
                listOf(TransactionStatus.SETTLED, TransactionStatus.PENDING, TransactionStatus.PENDING),
                parcels().map { ledger.status(it) },
            )
            assertEquals(LocalDate(2026, 6, 10), seriesRepository.stored.single().startDate)
        }

    @Test
    fun `GIVEN a purchase in november WHEN creating on the next statement THEN dates cross the year`() = runTest {
        create(purchase(LocalDate(2026, 11, 20)))

        assertEquals(
            listOf(LocalDate(2026, 11, 20), LocalDate(2026, 12, 20), LocalDate(2027, 1, 20)),
            parcels().map { it.date },
        )
        assertTrue(parcels().all { it.onNextStatement })
    }

    @Test
    fun `GIVEN a purchase on the 31st WHEN creating on the next statement THEN short months keep their last day`() =
        runTest {
            create(purchase(LocalDate(2026, 1, 31)))

            assertEquals(
                listOf(LocalDate(2026, 1, 31), LocalDate(2026, 2, 28), LocalDate(2026, 3, 31)),
                parcels().map { it.date },
            )
        }

    @Test
    fun `GIVEN an account without the statement WHEN choosing the next statement THEN nothing is marked`() = runTest {
        create(purchase(LocalDate(2026, 8, 10), accountId = "plain"))

        assertTrue(parcels().none { it.onNextStatement })
    }

    @Test
    fun `GIVEN a plain purchase WHEN creating THEN nothing is marked`() = runTest {
        create(purchase(LocalDate(2026, 8, 10), nextStatement = false))

        assertTrue(parcels().none { it.onNextStatement })
    }

    @Test
    fun `GIVEN a saved entry WHEN converting on the next statement THEN it keeps its id and is marked`() =
        runTest {
            val date = LocalDate(2026, 6, 10)
            transactions.upsert(transaction("loose", date = date, accountId = "a", categoryId = "food"))

            val result = convert("loose", purchase(date))

            assertIs<FinanceResult.Success<*>>(result)
            val first = parcels().first()
            assertEquals("loose", first.id)
            assertEquals(LocalDate(2026, 6, 10), first.date)
            assertTrue(parcels().all { it.onNextStatement && !it.settled })
        }

    @Test
    fun `GIVEN marked installments WHEN editing this and next to an account without statement THEN marks go`() =
        runTest {
            create(purchase(LocalDate(2026, 8, 10)))

            val result = edit(parcels()[1].id, SeriesScope.THIS_AND_NEXT, OccurrenceEdit(accountId = "plain"))

            assertIs<FinanceResult.Success<*>>(result)
            assertEquals(listOf(true, false, false), parcels().map { it.onNextStatement })
        }

    @Test
    fun `GIVEN marked installments WHEN deleting this and next THEN the pending ones from it go`() = runTest {
        create(purchase(LocalDate(2026, 8, 10)))

        delete(parcels()[1].id, SeriesScope.THIS_AND_NEXT)

        assertEquals(listOf(LocalDate(2026, 8, 10)), parcels().map { it.date })
    }

    @Test
    fun `GIVEN marked installments WHEN the account drops its statement THEN the marks and dates stay pending`() =
        runTest {
            create(purchase(LocalDate(2026, 6, 10), accountId = "target"))
            val before = parcels()

            save(
                AccountDraft(
                    id = "target", name = "Target", sigla = "TG", kind = AccountKind.CHECKING,
                    openingBalanceCents = 0L, openingDate = LocalDate(2026, 1, 1), includeInTotal = true,
                    statementClosingDay = null, institutionIspb = null,
                ),
            )

            assertEquals(before.map { it.date }, parcels().map { it.date })
            assertTrue(parcels().all { it.onNextStatement && !it.settled })
        }

    private fun paidEntry(date: LocalDate) =
        transaction("loose", amountCents = -30_000L, date = date, settled = true, accountId = "a", categoryId = "food")

    private fun ledger() = Ledger(accounts.stored, transactions.stored, clock.today)

    @Test
    fun `GIVEN the month before the statement starts WHEN choosing the next statement THEN it lands in the first one`() =
        runTest {
            create(purchase(LocalDate(2026, 6, 10), accountId = "late", count = 2))

            assertEquals(listOf(LocalDate(2026, 6, 10), LocalDate(2026, 7, 10)), parcels().map { it.date })
            assertTrue(parcels().all { it.onNextStatement && it.autoSettle && !it.settled })
        }

    @Test
    fun `GIVEN two months before the statement starts WHEN choosing the next statement THEN nothing is marked`() =
        runTest {
            create(purchase(LocalDate(2026, 5, 10), accountId = "late"))

            assertEquals(
                listOf(LocalDate(2026, 5, 10), LocalDate(2026, 6, 10), LocalDate(2026, 7, 10)),
                parcels().map { it.date },
            )
            assertTrue(parcels().none { it.onNextStatement })
        }

    @Test
    fun `GIVEN an account closing on day 31 WHEN choosing the next statement THEN the choice applies as before`() =
        runTest {
            create(purchase(LocalDate(2026, 6, 10), accountId = "old"))

            assertEquals(LocalDate(2026, 6, 10), parcels().first().date)
            assertTrue(parcels().all { it.onNextStatement })
        }

    @Test
    fun `GIVEN a series on the next statement WHEN undoing the creation THEN everything is removed`() = runTest {
        val saved = (create(purchase(LocalDate(2026, 6, 10))) as FinanceResult.Success).value

        UndoCreateSeriesUseCase(seriesRepository, transactions, clock)(saved)

        assertTrue(transactions.stored.isEmpty())
        assertTrue(seriesRepository.stored.isEmpty())
    }

    @Test
    fun `GIVEN marks from the second WHEN editing this and next THEN dates follow and marks stay`() =
        runTest {
            create(purchase(LocalDate(2026, 8, 10), nextStatement = false))
            val second = parcels()[1]
            parcels().drop(1).forEach { transactions.upsert(it.copy(onNextStatement = true)) }

            val result = edit(second.id, SeriesScope.THIS_AND_NEXT, OccurrenceEdit(dayOfMonth = 15))

            assertIs<FinanceResult.Success<*>>(result)
            assertEquals(
                listOf(LocalDate(2026, 8, 10), LocalDate(2026, 9, 15), LocalDate(2026, 10, 15)),
                parcels().map { it.date },
            )
            assertEquals(listOf(false, true, true), parcels().map { it.onNextStatement })
        }

    @Test
    fun `GIVEN an old purchase WHEN choosing the next statement THEN the started statement months are on it`() =
        runTest {
            clock.today = LocalDate(2026, 6, 20)
            assertEquals(0L, ledger().balance("a"))

            create(purchase(LocalDate(2026, 3, 20), count = 6))

            val after = ledger()
            assertTrue(parcels().all { it.onNextStatement && !it.settled })
            assertEquals(listOf(true, true, true, false, false, false), parcels().map { after.isSettled(it) })
            assertEquals(-15_000L, after.balance("a"))
        }

    @Test
    fun `GIVEN a purchase whose statement month is the current one WHEN creating it paid THEN the statement counts it`() =
        runTest {
            clock.today = LocalDate(2026, 6, 20)
            create(purchase(LocalDate(2026, 5, 20), firstSettled = true))

            assertTrue(parcels().all { !it.settled })
            assertEquals(-10_000L, ledger().balance("a"))
        }

    @Test
    fun `GIVEN a paid entry WHEN converting it on the next statement THEN the first installment stays paid`() =
        runTest {
            val date = LocalDate(2026, 6, 10)
            transactions.upsert(paidEntry(date))
            assertEquals(-30_000L, ledger().balance("a"))

            convert("loose", purchase(date, firstSettled = true))

            assertEquals("loose", parcels().first().id)
            assertEquals(listOf(date, null, null), parcels().map { it.date.takeIf { _ -> it.settled } })
            assertEquals(-10_000L, ledger().balance("a"))
        }

    @Test
    fun `GIVEN an old paid entry WHEN converting it on the next statement THEN the started months are on it`() =
        runTest {
            clock.today = LocalDate(2026, 6, 20)
            val date = LocalDate(2026, 3, 20)
            transactions.upsert(paidEntry(date))

            convert("loose", purchase(date, count = 6, firstSettled = true))

            assertTrue(parcels().all { !it.settled })
            assertEquals(-15_000L, ledger().balance("a"))
        }
}
