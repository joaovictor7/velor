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
import kotlin.test.assertNull

class StatementClosingUseCasesTest {

    private val accounts = FakeFinancialAccountRepository(
        listOf(
            account("a", settleInstallmentsFrom = LocalDate(2026, 1, 1), statementClosingDay = 20),
            account("usd", settleInstallmentsFrom = LocalDate(2026, 1, 1), statementClosingDay = 10, currency = "USD"),
            account("plain"),
            account("old", settleInstallmentsFrom = LocalDate(2026, 3, 1)),
            account("late", settleInstallmentsFrom = LocalDate(2026, 12, 1), statementClosingDay = 25),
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
    private val move = MoveInstallmentStatementUseCase(seriesRepository, transactions, accounts, clock)
    private val undo = UndoSeriesChangeUseCase(seriesRepository, clock)
    private val edit = EditSeriesOccurrenceUseCase(seriesRepository, transactions, accounts, categories, clock)
    private val delete = DeleteSeriesOccurrenceUseCase(seriesRepository, transactions, accounts, clock)
    private val save = SaveAccountUseCase(accounts, transactions, clock, ids)

    private fun purchase(
        date: LocalDate,
        accountId: String = "a",
        count: Int = 3,
        afterClosing: Boolean = false,
        firstSettled: Boolean = false,
    ) = SeriesDraft(
        id = "s1",
        kind = SeriesKind.INSTALLMENT,
        type = TransactionType.EXPENSE,
        amountMagnitudeCents = 30_000L,
        installments = count,
        date = date,
        firstSettled = firstSettled,
        afterStatementClosing = afterClosing,
        accountId = accountId,
        categoryId = "food",
    )

    private fun installment(id: String) =
        transaction(id, date = LocalDate(2026, 5, 20), accountId = "target", installmentNumber = 1)

    private fun dates() = transactions.stored.sortedBy { it.installmentNumber }.map { it.date }

    private fun draft(day: Int? = null, settle: Boolean = false, kind: AccountKind = AccountKind.CHECKING) =
        AccountDraft(
            id = "target",
            name = "Target",
            sigla = "TG",
            kind = kind,
            openingBalanceCents = 0L,
            openingDate = LocalDate(2026, 1, 1),
            includeInTotal = true,
            settleInstallments = settle,
            statementClosingDay = day,
            institutionIspb = null,
        )

    @Test
    fun `GIVEN a purchase in a future month WHEN choosing the next statement THEN they start a month later`() =
        runTest {
            create(purchase(LocalDate(2026, 8, 10), afterClosing = true))

            assertEquals(
                listOf(LocalDate(2026, 9, 10), LocalDate(2026, 10, 10), LocalDate(2026, 11, 10)),
                dates(),
            )
        }

    @Test
    fun `GIVEN a purchase in a future month WHEN keeping the statement of its month THEN none is born paid`() =
        runTest {
            create(purchase(LocalDate(2026, 8, 10), afterClosing = false))

            val ledger = Ledger(accounts.stored, transactions.stored, TODAY)
            assertEquals(LocalDate(2026, 8, 10), dates().first())
            assertEquals(setOf(TransactionStatus.PENDING), transactions.stored.map { ledger.status(it) }.toSet())
        }

    @Test
    fun `GIVEN a purchase today on the next statement WHEN asking for the first paid THEN it is not born paid`() =
        runTest {
            create(purchase(TODAY, afterClosing = true, firstSettled = true))

            assertEquals(setOf<LocalDate?>(null), transactions.stored.map { it.settledOn }.toSet())
            assertEquals(LocalDate(2026, 7, 15), dates().first())
        }

    @Test
    fun `GIVEN an account without the statement WHEN choosing the next statement THEN the choice is ignored`() =
        runTest {
            create(purchase(LocalDate(2026, 8, 10), accountId = "plain", afterClosing = true))

            assertEquals(LocalDate(2026, 8, 10), dates().first())
        }

    @Test
    fun `GIVEN an account in the old mode WHEN choosing the next statement THEN the choice applies as before`() =
        runTest {
            create(purchase(LocalDate(2026, 6, 10), accountId = "old", afterClosing = true))

            assertEquals(LocalDate(2026, 7, 10), dates().first())
        }

    @Test
    fun `GIVEN a purchase across the year WHEN moving forward and undoing THEN everything returns as it was`() =
        runTest {
            create(purchase(LocalDate(2026, 11, 20)))
            val before = transactions.stored.sortedBy { it.id }
            val first = transactions.stored.first { it.installmentNumber == 2 }

            val saved = (move(first.id, StatementDirection.NEXT) as FinanceResult.Success).value
            assertEquals(
                listOf(LocalDate(2026, 11, 20), LocalDate(2027, 1, 20), LocalDate(2027, 2, 20)),
                dates(),
            )
            undo(saved)

            assertEquals(before.map { it.date }, transactions.stored.sortedBy { it.id }.map { it.date })
            assertEquals(before.map { it.id }, transactions.stored.sortedBy { it.id }.map { it.id })
        }

    @Test
    fun `GIVEN a foreign currency card WHEN moving THEN currency and amounts stay`() = runTest {
        create(purchase(LocalDate(2026, 8, 5), accountId = "usd"))
        val amounts = transactions.stored.sortedBy { it.installmentNumber }.map { it.amountCents }

        val target = transactions.stored.first { it.installmentNumber == 1 }
        assertIs<FinanceResult.Success<*>>(move(target.id, StatementDirection.NEXT))

        assertEquals(setOf("USD"), transactions.stored.map { it.currency }.toSet())
        assertEquals(amounts, transactions.stored.sortedBy { it.installmentNumber }.map { it.amountCents })
        assertEquals(LocalDate(2026, 9, 5), dates().first())
    }

    @Test
    fun `GIVEN an account without the statement WHEN moving THEN it fails and nothing changes`() = runTest {
        create(purchase(LocalDate(2026, 8, 10), accountId = "plain"))
        val before = dates()
        val target = transactions.stored.first { it.installmentNumber == 1 }

        val result = move(target.id, StatementDirection.NEXT)

        assertIs<FinanceResult.Failure>(result)
        assertEquals(FinanceError.StatementNotEnabled, result.error)
        assertEquals(before, dates())
    }

    @Test
    fun `GIVEN a transaction that is not in a series WHEN moving THEN it fails with not editable`() = runTest {
        transactions.upsert(transaction("loose", date = TODAY, accountId = "a"))

        val result = move("loose", StatementDirection.NEXT)

        assertIs<FinanceResult.Failure>(result)
        assertEquals(FinanceError.NotEditableTransaction, result.error)
    }

    @Test
    fun `GIVEN moved installments WHEN editing this and next THEN the edit follows the new dates`() = runTest {
        create(purchase(LocalDate(2026, 8, 10)))
        val second = transactions.stored.first { it.installmentNumber == 2 }
        move(second.id, StatementDirection.NEXT)

        val result = edit(second.id, SeriesScope.THIS_AND_NEXT, OccurrenceEdit(dayOfMonth = 15))

        assertIs<FinanceResult.Success<*>>(result)
        assertEquals(
            listOf(LocalDate(2026, 8, 10), LocalDate(2026, 10, 15), LocalDate(2026, 11, 15)),
            dates(),
        )
    }

    @Test
    fun `GIVEN moved installments WHEN deleting this and next THEN only the pending ones from it go`() = runTest {
        create(purchase(LocalDate(2026, 8, 10)))
        val second = transactions.stored.first { it.installmentNumber == 2 }
        move(second.id, StatementDirection.NEXT)

        delete(second.id, SeriesScope.THIS_AND_NEXT)

        assertEquals(listOf(LocalDate(2026, 8, 10)), dates())
    }

    @Test
    fun `GIVEN an account without a day WHEN informing it the first time THEN the statement turns on this month`() =
        runTest {
            accounts.upsert(account("target"))

            save(draft(day = 25))

            val stored = accounts.get("target")!!
            assertEquals(25, stored.statementClosingDay)
            assertEquals(LocalDate(2026, 6, 1), stored.settleInstallmentsFrom)
        }

    @Test
    fun `GIVEN a day already informed WHEN changing it THEN the start month and the installments are untouched`() =
        runTest {
            accounts.upsert(account("target", settleInstallmentsFrom = LocalDate(2026, 3, 1), statementClosingDay = 10))
            transactions.upsert(installment("p1"))

            save(draft(day = 28))

            val stored = accounts.get("target")!!
            assertEquals(28, stored.statementClosingDay)
            assertEquals(LocalDate(2026, 3, 1), stored.settleInstallmentsFrom)
            assertEquals(emptyList(), accounts.settledInstallments)
            assertNull(transactions.get("p1")!!.settledOn)
        }

    @Test
    fun `GIVEN a day informed WHEN removing it THEN the statement turns off and installments get a payment date`() =
        runTest {
            accounts.upsert(account("target", settleInstallmentsFrom = LocalDate(2026, 5, 1), statementClosingDay = 10))
            transactions.upsert(installment("p1"))

            save(draft(day = null, settle = true))

            val stored = accounts.get("target")!!
            assertNull(stored.statementClosingDay)
            assertNull(stored.settleInstallmentsFrom)
            assertEquals(listOf("p1"), accounts.settledInstallments.map { it.id })
        }

    @Test
    fun `GIVEN the old mode without a day WHEN saving with the option on THEN nothing changes`() = runTest {
        accounts.upsert(account("target", settleInstallmentsFrom = LocalDate(2026, 3, 1)))

        save(draft(day = null, settle = true))

        val stored = accounts.get("target")!!
        assertNull(stored.statementClosingDay)
        assertEquals(LocalDate(2026, 3, 1), stored.settleInstallmentsFrom)
    }

    @Test
    fun `GIVEN the old mode WHEN informing the day THEN the start month stays and the day is stored`() = runTest {
        accounts.upsert(account("target", settleInstallmentsFrom = LocalDate(2026, 3, 1)))

        save(draft(day = 15))

        val stored = accounts.get("target")!!
        assertEquals(15, stored.statementClosingDay)
        assertEquals(LocalDate(2026, 3, 1), stored.settleInstallmentsFrom)
    }

    @Test
    fun `GIVEN a day outside 1 to 31 WHEN saving THEN it fails and nothing is written`() = runTest {
        accounts.upsert(account("target"))

        listOf(0, 32, -1).forEach { day ->
            val result = save(draft(day = day))
            assertIs<FinanceResult.Failure>(result)
            assertEquals(FinanceError.InvalidStatementClosingDay, result.error)
        }
        assertNull(accounts.get("target")!!.statementClosingDay)
    }

    @Test
    fun `GIVEN a kind that does not allow the statement WHEN informing the day THEN it is stored off`() = runTest {
        accounts.upsert(account("target"))

        save(draft(day = 10, kind = AccountKind.CASH))

        val stored = accounts.get("target")!!
        assertNull(stored.statementClosingDay)
        assertNull(stored.settleInstallmentsFrom)
    }

    @Test
    fun `GIVEN a purchase the month before the statement starts WHEN choosing the next statement THEN it lands in the first one`() =
        runTest {
            create(purchase(LocalDate(2026, 11, 28), accountId = "late", count = 2, afterClosing = true))

            assertEquals(listOf(LocalDate(2026, 12, 28), LocalDate(2027, 1, 28)), dates())
            assertEquals(setOf<LocalDate?>(null), transactions.stored.map { it.settledOn }.toSet())
            assertEquals(setOf(true), transactions.stored.map { it.autoSettle }.toSet())
        }

    @Test
    fun `GIVEN a purchase two months before the statement WHEN choosing the next statement THEN the choice is ignored`() =
        runTest {
            create(purchase(LocalDate(2026, 10, 28), accountId = "late", count = 2, afterClosing = true))

            assertEquals(listOf(LocalDate(2026, 10, 28), LocalDate(2026, 11, 28)), dates())
        }

    @Test
    fun `GIVEN a purchase the month before the statement WHEN keeping its own month THEN it stays`() =
        runTest {
            create(purchase(LocalDate(2026, 11, 28), accountId = "late", count = 2, afterClosing = false))
            assertEquals(LocalDate(2026, 11, 28), dates().first())
        }

    @Test
    fun `GIVEN a purchase in the first month of the statement WHEN keeping its month THEN it stays`() = runTest {
        create(purchase(LocalDate(2026, 12, 10), accountId = "late", count = 2, afterClosing = false))

        assertEquals(listOf(LocalDate(2026, 12, 10), LocalDate(2027, 1, 10)), dates())
    }

    @Test
    fun `GIVEN an installment taken off the statement WHEN moving and undoing THEN it joins and then returns`() =
        runTest {
            create(purchase(LocalDate(2026, 8, 10)))
            val second = transactions.stored.first { it.installmentNumber == 2 }
            transactions.upsert(second.copy(autoSettle = false))

            val saved = (move(second.id, StatementDirection.NEXT) as FinanceResult.Success).value
            assertEquals(true, transactions.stored.first { it.id == second.id }.autoSettle)
            assertEquals(true, transactions.stored.first { it.installmentNumber == 3 }.autoSettle)

            undo(saved)

            assertEquals(false, transactions.stored.first { it.id == second.id }.autoSettle)
            assertEquals(second.date, transactions.stored.first { it.id == second.id }.date)
        }

    @Test
    fun `GIVEN the first installment at the start of the statement WHEN moving back THEN the use case fails`() =
        runTest {
            create(purchase(LocalDate(2026, 12, 10), accountId = "late", count = 2))
            val before = transactions.stored.sortedBy { it.id }

            val result = move(transactions.stored.first { it.installmentNumber == 1 }.id, StatementDirection.PREVIOUS)

            assertIs<FinanceResult.Failure>(result)
            assertEquals(FinanceError.StatementMoveBlocked, result.error)
            assertEquals(before, transactions.stored.sortedBy { it.id })
        }
}
