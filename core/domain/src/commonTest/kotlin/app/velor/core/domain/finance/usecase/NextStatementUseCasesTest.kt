package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.FakeIdGenerator
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.AccountDraft
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.SeriesDraft
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionStatus
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.OccurrenceEdit
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.rule.StatementDirection
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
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
            account("usd", settleInstallmentsFrom = LocalDate(2026, 1, 1), statementClosingDay = 10, currency = "USD"),
            account("plain"),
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
    private val create = CreateSeriesUseCase(seriesRepository, accounts, categories, clock, ids)
    private val convert = ConvertToSeriesUseCase(seriesRepository, transactions, accounts, categories, clock, ids)
    private val move = MoveInstallmentStatementUseCase(seriesRepository, transactions, accounts, clock)
    private val undo = UndoSeriesChangeUseCase(seriesRepository, clock)
    private val edit = EditSeriesOccurrenceUseCase(seriesRepository, transactions, accounts, categories, clock)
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
            assertEquals(setOf<LocalDate?>(null), parcels().map { it.settledOn }.toSet())
            val ledger = Ledger(accounts.stored, transactions.stored, TODAY)
            assertEquals(setOf(TransactionStatus.PENDING), parcels().map { ledger.status(it) }.toSet())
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

            val result = convert("loose", purchase(date, firstSettled = true))

            assertIs<FinanceResult.Success<*>>(result)
            val first = parcels().first()
            assertEquals("loose", first.id)
            assertEquals(LocalDate(2026, 6, 10), first.date)
            assertTrue(parcels().all { it.onNextStatement && it.settledOn == null })
        }

    @Test
    fun `GIVEN a foreign currency card WHEN turning the mark on and undoing THEN everything returns as it was`() =
        runTest {
            create(purchase(LocalDate(2026, 11, 20), accountId = "usd", nextStatement = false))
            val before = parcels()
            val second = before.first { it.installmentNumber == 2 }

            val saved = (move(second.id, StatementDirection.NEXT) as FinanceResult.Success).value
            assertEquals(listOf(false, true, true), parcels().map { it.onNextStatement })
            assertEquals(before.map { it.date }, parcels().map { it.date })
            assertEquals(setOf("USD"), parcels().map { it.currency }.toSet())
            undo(saved)

            assertEquals(before.map { it.onNextStatement }, parcels().map { it.onNextStatement })
            assertEquals(before.map { it.autoSettle }, parcels().map { it.autoSettle })
        }

    @Test
    fun `GIVEN marked installments WHEN turning the mark off from the first THEN the first rejoins the statement`() =
        runTest {
            create(purchase(LocalDate(2026, 3, 20)))
            val first = parcels().first()

            val result = move(first.id, StatementDirection.PREVIOUS)

            assertIs<FinanceResult.Success<*>>(result)
            val ledger = Ledger(accounts.stored, transactions.stored, TODAY)
            assertEquals(setOf(TransactionStatus.ON_STATEMENT), parcels().map { ledger.status(it) }.toSet())
        }

    @Test
    fun `GIVEN marked installments WHEN turning the mark off in the middle THEN it is blocked and nothing changes`() =
        runTest {
            create(purchase(LocalDate(2026, 3, 20)))

            val result = move(parcels()[1].id, StatementDirection.PREVIOUS)

            assertIs<FinanceResult.Failure>(result)
            assertEquals(FinanceError.StatementMoveBlocked, result.error)
            assertTrue(parcels().all { it.onNextStatement })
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
            create(purchase(LocalDate(2026, 3, 20), accountId = "target"))
            val before = parcels()

            save(
                AccountDraft(
                    id = "target", name = "Target", sigla = "TG", kind = AccountKind.CHECKING,
                    openingBalanceCents = 0L, openingDate = LocalDate(2026, 1, 1), includeInTotal = true,
                    settleInstallments = false, statementClosingDay = null, institutionIspb = null,
                ),
            )

            assertEquals(before.map { it.date }, parcels().map { it.date })
            assertTrue(parcels().all { it.onNextStatement && it.settledOn == null })
        }
}
