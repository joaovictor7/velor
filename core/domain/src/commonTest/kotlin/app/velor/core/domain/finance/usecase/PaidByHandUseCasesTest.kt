package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.FakeIdGenerator
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.transaction
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.SeriesDraft
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionStatus
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.OccurrenceEdit
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.rule.StatementDirection
import app.velor.core.domain.finance.rule.markPending
import app.velor.core.domain.finance.rule.statementPositionOf
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PaidByHandUseCasesTest {

    private val accounts = FakeFinancialAccountRepository(
        listOf(
            account("a", settleInstallmentsFrom = LocalDate(2026, 1, 1), statementClosingDay = 20),
            account("plain"),
        ),
    )
    private val categories = FakeCategoryRepository(
        listOf(Category("food", "Food", "FO", CategoryFlow.EXPENSE, createdAt = NOW, updatedAt = NOW)),
    )
    private val transactions = FakeFinancialTransactionRepository()
    private val seriesRepository = FakeTransactionSeriesRepository(transactions = transactions)
    private val clock = FakeFinanceClock(today = TODAY, now = NOW)
    private val create = CreateSeriesUseCase(seriesRepository, accounts, categories, clock, FakeIdGenerator())
    private val move = MoveInstallmentStatementUseCase(seriesRepository, transactions, accounts, clock)
    private val edit = EditSeriesOccurrenceUseCase(seriesRepository, transactions, accounts, categories, clock)
    private val convert =
        ConvertToSeriesUseCase(seriesRepository, transactions, accounts, categories, clock, FakeIdGenerator())

    private fun automatic() = seriesRepository.stored.single().autoSettle

    private fun purchase(firstSettled: Boolean = false, accountId: String = "a") = SeriesDraft(
        id = "s1",
        kind = SeriesKind.INSTALLMENT,
        type = TransactionType.EXPENSE,
        amountMagnitudeCents = 30_000L,
        installments = 3,
        date = LocalDate(2026, 6, 10),
        firstSettled = firstSettled,
        autoSettle = false,
        accountId = accountId,
        categoryId = "food",
    )

    private fun parcels() = transactions.stored.sortedBy { it.installmentNumber }

    private fun statuses(today: LocalDate = TODAY) =
        parcels().map { Ledger(accounts.stored, transactions.stored, today).status(it) }

    @Test
    fun `GIVEN a purchase paid by hand WHEN creating with the first paid THEN only it is paid`() = runTest {
        create(purchase(firstSettled = true))

        assertFalse(automatic())
        assertTrue(parcels().none { it.autoSettle })
        assertEquals(listOf(true, false, false), parcels().map { it.settled })
        assertEquals(
            listOf(TransactionStatus.SETTLED, TransactionStatus.PENDING, TransactionStatus.PENDING),
            statuses(),
        )
    }

    @Test
    fun `GIVEN a purchase paid by hand on this statement WHEN the months pass THEN nothing is paid`() = runTest {
        create(purchase())

        assertTrue(statuses(LocalDate(2026, 12, 1)).all { it == TransactionStatus.PENDING })
    }

    @Test
    fun `GIVEN an account without a statement WHEN creating by hand THEN the choice has no effect`() = runTest {
        create(purchase(accountId = "plain"))

        assertTrue(automatic())
        assertTrue(parcels().all { it.autoSettle })
    }

    @Test
    fun `GIVEN a purchase paid by hand WHEN moving with the arrows THEN nothing returns to the statement`() = runTest {
        create(purchase())

        move(parcels()[1].id, StatementDirection.NEXT)

        assertTrue(parcels().none { it.autoSettle })
        assertEquals(listOf(false, true, true), parcels().map { it.onNextStatement })
        val position = statementPositionOf(
            seriesRepository.stored.single(), parcels(), parcels()[1], accounts.stored.first(), NOW,
        )
        assertTrue(position!!.followsStatement)
    }

    @Test
    fun `GIVEN a purchase paid by hand WHEN editing one and the next ones THEN it stays paid by hand`() = runTest {
        create(purchase())

        edit(parcels()[0].id, SeriesScope.THIS_ONLY, OccurrenceEdit(amountCents = -5_000L))
        edit(parcels()[1].id, SeriesScope.THIS_AND_NEXT, OccurrenceEdit(accountId = "plain"))

        assertFalse(automatic())
        assertTrue(parcels().none { it.autoSettle })
    }

    @Test
    fun `GIVEN a saved entry WHEN converting it into a purchase paid by hand THEN the series keeps the choice`() =
        runTest {
            transactions.upsert(transaction("loose", date = LocalDate(2026, 6, 10), categoryId = "food"))

            convert("loose", purchase())

            assertFalse(automatic())
            assertTrue(parcels().none { it.autoSettle })
        }

    @Test
    fun `GIVEN every installment unmarked one by one WHEN moving with the arrows THEN the target rejoins`() = runTest {
        create(purchase().copy(autoSettle = true))
        parcels().forEach { transactions.upsert(it.copy(autoSettle = false)) }

        val position = statementPositionOf(
            seriesRepository.stored.single(), parcels(), parcels()[1], accounts.stored.first(), NOW,
        )
        move(parcels()[1].id, StatementDirection.NEXT)

        assertFalse(position!!.followsStatement)
        assertEquals(listOf(false, true, false), parcels().map { it.autoSettle })
    }

    @Test
    fun `GIVEN a paid installment of a purchase paid by hand WHEN marking it pending THEN only paid changes`() =
        runTest {
            create(purchase(firstSettled = true))
            val paid = parcels().first()

            val pending = paid.markPending(Ledger(accounts.stored, transactions.stored, TODAY), NOW)

            assertEquals(paid.copy(settled = false, updatedAt = NOW), pending)
        }
}
