package app.velor.core.domain.finance.usecase

import app.velor.core.domain.finance.FakeIdGenerator
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.SeriesDraft
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.model.TransactionDraft
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.rule.InstallmentPurchaseTotals
import app.velor.core.domain.finance.rule.Ledger
import app.velor.core.domain.finance.rule.OccurrenceEdit
import app.velor.core.domain.finance.rule.SeriesScope
import app.velor.core.domain.finance.rule.installmentPurchaseTotals
import app.velor.core.domain.finance.rule.seriesScopeReaches
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import app.velor.core.testing.finance.FakeCategoryRepository
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeTagRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FreeEditingUseCasesTest : BaseTest() {

    private val statementAccount = account("card", settleInstallmentsFrom = LocalDate(2026, 6, 1), statementClosingDay = 10)
    private val accounts = FakeFinancialAccountRepository(
        listOf(account("a"), account("b"), statementAccount, account("usd", currency = "USD")),
    )
    private val categories = FakeCategoryRepository(
        listOf(
            Category("food", "Food", "FO", CategoryFlow.EXPENSE, createdAt = NOW, updatedAt = NOW),
            Category("pay", "Pay", "PA", CategoryFlow.INCOME, createdAt = NOW, updatedAt = NOW),
        ),
    )
    private val transactions = FakeFinancialTransactionRepository()
    private val seriesRepository = FakeTransactionSeriesRepository(transactions = transactions)
    private val clock = FakeFinanceClock(today = TODAY, now = NOW)
    private val ids = FakeIdGenerator()
    private val create = CreateSeriesUseCase(
        seriesRepository, accounts, categories, clock, ids, tags = FakeTagRepository(),
    )
    private val edit = EditSeriesOccurrenceUseCase(
        seriesRepository, transactions, accounts, categories, clock, tags = FakeTagRepository(),
    )
    private val delete = DeleteSeriesOccurrenceUseCase(seriesRepository, transactions, accounts, clock)
    private val undo = UndoSeriesChangeUseCase(seriesRepository, clock)
    private val convert = ConvertToSeriesUseCase(
        seriesRepository, transactions, accounts, categories, clock, ids, tags = FakeTagRepository(),
    )
    private val undoCreate = UndoCreateSeriesUseCase(seriesRepository, transactions, clock)
    private val complete = CompleteMonthlyOccurrencesUseCase(seriesRepository, clock, ids)
    private val editAdjustment = EditBalanceAdjustmentUseCase(transactions, clock)
    private val undoSave = UndoSaveTransactionUseCase(transactions, clock)
    private val save = SaveTransactionUseCase(transactions, accounts, categories, clock, tags = FakeTagRepository())

    private fun <T> FinanceResult<T>.value() = (this as FinanceResult.Success).value

    private fun FinanceResult<*>.error() = (this as FinanceResult.Failure).error

    private suspend fun balance(accountId: String): Long =
        Ledger(accounts.observeAll().first(), transactions.observeAll().first(), TODAY).balance(accountId)

    private suspend fun snapshot() = seriesRepository.stored to transactions.observeAll().first().sortedBy { it.id }

    private suspend fun createInstallments(account: String = "a", firstSettled: Boolean = true) = create(
        SeriesDraft(
            id = "p1", kind = SeriesKind.INSTALLMENT, type = TransactionType.EXPENSE, amountMagnitudeCents = 30_000L,
            installments = 3, date = LocalDate(2026, 5, 10), firstSettled = firstSettled, accountId = account,
            categoryId = "food", description = "Phone",
        ),
    ).value()

    private suspend fun rows() = transactions.getBySeries("p1").sortedBy { it.installmentNumber }

    @Test
    fun `GIVEN a paid installment WHEN changing only its value THEN the others stay and the balance and total follow`() =
        runTest {
            createInstallments()
            val before = snapshot()
            val paid = rows().first()
            assertEquals(-10_000L, balance("a"))

            val saved = edit(paid.id, SeriesScope.THIS_ONLY, OccurrenceEdit(amountCents = -12_000L)).value()

            assertEquals(listOf(-12_000L, -10_000L, -10_000L), rows().map { it.amountCents })
            assertEquals(-32_000L, seriesRepository.stored.single().amountCents)
            assertEquals(-12_000L, balance("a"))
            undo(saved)
            assertEquals(before, snapshot())
            assertEquals(-10_000L, balance("a"))
        }

    @Test
    fun `GIVEN installments WHEN asking the totals THEN the old and the new purchase total come from the sum`() =
        runTest {
            createInstallments()
            val target = rows()[1]
            val list = accounts.observeAll().first()

            val one = installmentPurchaseTotals(
                seriesRepository.stored.single(), rows(), target.id, SeriesScope.THIS_ONLY, -12_000L, list, TODAY,
            )
            val fromHere = installmentPurchaseTotals(
                seriesRepository.stored.single(), rows(), target.id, SeriesScope.THIS_AND_NEXT, -12_000L, list, TODAY,
            )

            assertEquals(InstallmentPurchaseTotals(-30_000L, -32_000L), one)
            assertEquals(InstallmentPurchaseTotals(-30_000L, -34_000L), fromHere)
        }

    @Test
    fun `GIVEN a paid first installment WHEN listing the reach THEN only this takes it and this and next skips it`() =
        runTest {
            createInstallments()
            val first = rows().first()

            val reaches = seriesReachesOf(first.id).associateBy { it.scope }
            val onlyThis = reaches.getValue(SeriesScope.THIS_ONLY)
            val andNext = reaches.getValue(SeriesScope.THIS_AND_NEXT)

            assertEquals(listOf(first.id), onlyThis.valueChangeable.map { it.id })
            assertEquals(rows().map { it.id }, andNext.reached.map { it.id })
            assertEquals(rows().drop(1).map { it.id }, andNext.valueChangeable.map { it.id })
            assertEquals(false, andNext.followsFuture)
        }

    private suspend fun seriesReachesOf(targetId: String) = seriesScopeReaches(
        seriesRepository.stored.single(), rows(), targetId, accounts.observeAll().first(), TODAY,
    )!!

    @Test
    fun `GIVEN installments WHEN editing the type or the count THEN it is refused and nothing is written`() = runTest {
        createInstallments()
        val writes = seriesRepository.applied.size
        val target = rows()[1].id

        assertEquals(
            FinanceError.SeriesTypeLocked,
            edit(target, SeriesScope.THIS_ONLY, OccurrenceEdit(type = TransactionType.INCOME)).error(),
        )
        assertEquals(
            FinanceError.InstallmentCountLocked,
            edit(target, SeriesScope.THIS_ONLY, OccurrenceEdit(installments = 5)).error(),
        )
        assertEquals(writes, seriesRepository.applied.size)
    }

    @Test
    fun `GIVEN a paid installment WHEN editing this and the next THEN it stays and date or paid are refused`() =
        runTest {
            createInstallments()
            val before = snapshot()
            val second = rows()[1]

            assertEquals(
                FinanceError.ScopeNotAllowed,
                edit(second.id, SeriesScope.THIS_AND_NEXT, OccurrenceEdit(settled = true)).error(),
            )
            val saved = edit(rows().first().id, SeriesScope.THIS_AND_NEXT, OccurrenceEdit(amountCents = -5_000L)).value()

            assertEquals(listOf(-10_000L, -5_000L, -5_000L), rows().map { it.amountCents })
            assertEquals(-20_000L, seriesRepository.stored.single().amountCents)
            undo(saved)
            assertEquals(before, snapshot())
        }

    @Test
    fun `GIVEN a pending installment WHEN marking it paid and back THEN the balance follows and a future date is paid ahead`() =
        runTest {
            createInstallments()
            val second = rows()[1]

            val paid = edit(second.id, SeriesScope.THIS_ONLY, OccurrenceEdit(settled = true)).value()
            assertEquals(-20_000L, balance("a"))
            val pending = edit(second.id, SeriesScope.THIS_ONLY, OccurrenceEdit(settled = false)).value()
            assertEquals(-10_000L, balance("a"))
            val future = edit(
                second.id, SeriesScope.THIS_ONLY,
                OccurrenceEdit(settled = true, date = LocalDate(2026, 8, 1)),
            )

            val ahead = future.value()
            assertEquals(LocalDate(2026, 8, 1), transactions.get(second.id)?.date)
            assertTrue(transactions.get(second.id)!!.settled)
            assertEquals(-20_000L, balance("a"))
            undo(ahead)
            undo(pending)
            undo(paid)
            assertEquals(-10_000L, balance("a"))
        }

    @Test
    fun `GIVEN an installment on the statement WHEN marking it not paid THEN it leaves the statement and undo returns it`() =
        runTest {
            createInstallments(account = "card", firstSettled = false)
            val before = snapshot()
            val first = rows()[1]
            assertEquals(-10_000L, balance("card"))

            val saved = edit(first.id, SeriesScope.THIS_ONLY, OccurrenceEdit(settled = false)).value()

            assertEquals(0L, balance("card"))
            assertEquals(false, transactions.get(first.id)?.autoSettle)
            undo(saved)
            assertEquals(before, snapshot())
            assertEquals(-10_000L, balance("card"))
        }

    @Test
    fun `GIVEN a paid installment WHEN changing its account to another currency THEN it is refused`() = runTest {
        createInstallments()
        val writes = seriesRepository.applied.size

        val result = edit(rows().first().id, SeriesScope.THIS_ONLY, OccurrenceEdit(accountId = "usd"))

        assertEquals(FinanceError.CurrencyMismatch, result.error())
        assertEquals(writes, seriesRepository.applied.size)
    }

    @Test
    fun `GIVEN an edited installment WHEN deleting this and the next from another one THEN it is respected`() = runTest {
        createInstallments(firstSettled = false)
        val second = rows()[1]
        edit(second.id, SeriesScope.THIS_ONLY, OccurrenceEdit(amountCents = -7_000L, date = LocalDate(2026, 7, 20)))

        delete(rows()[2].id, SeriesScope.THIS_AND_NEXT)

        val left = rows()
        assertEquals(listOf(1, 2), left.map { it.installmentNumber })
        assertEquals(-7_000L, left[1].amountCents)
        assertEquals(LocalDate(2026, 7, 20), left[1].date)
    }

    @Test
    fun `GIVEN a monthly occurrence moved to another date WHEN completing THEN its month is not created twice`() =
        runTest {
            create(
                SeriesDraft(
                    id = "m1", kind = SeriesKind.MONTHLY, type = TransactionType.EXPENSE, amountMagnitudeCents = 5_000L,
                    date = LocalDate(2026, 6, 5), firstSettled = false, accountId = "a", categoryId = "food",
                ),
            )
            edit("m1@2026-07", SeriesScope.THIS_ONLY, OccurrenceEdit(date = LocalDate(2026, 8, 2)))
            val count = transactions.getBySeries("m1").size

            complete()

            assertEquals(count, transactions.getBySeries("m1").size)
            assertEquals(YearMonth(2026, 7), transactions.get("m1@2026-07")?.occurrenceMonth)
        }

    @Test
    fun `GIVEN a paid single entry WHEN turning it into installments THEN it is the first one and undo gives it back`() =
        runTest {
            val entry = transaction(
                "t1", amountCents = -30_000L, date = LocalDate(2026, 6, 10), settled = true,
                categoryId = "food",
            )
            transactions.upsert(entry)
            val before = snapshot()
            assertEquals(-30_000L, balance("a"))

            val saved = convert("t1", installmentDraft()).value()

            val converted = transactions.get("t1")!!
            assertEquals(1, converted.installmentNumber)
            assertEquals("p1", converted.seriesId)
            assertEquals(-10_000L, converted.amountCents)
            assertEquals(LocalDate(2026, 6, 10), converted.date)
            assertTrue(converted.settled)
            assertEquals(entry.createdAt, converted.createdAt)
            assertEquals(listOf(-10_000L, -10_000L, -10_000L), rows().map { it.amountCents })
            assertEquals(-10_000L, balance("a"))
            undoCreate(saved)
            assertNull(transactions.get("t1")?.seriesId)
            assertEquals(entry.copy(updatedAt = clock.now()), transactions.get("t1"))
            assertEquals(before.first, seriesRepository.stored)
            assertEquals(listOf("t1"), transactions.observeAll().first().map { it.id })
            assertEquals(-30_000L, balance("a"))
        }

    private fun installmentDraft() = SeriesDraft(
        id = "p1", kind = SeriesKind.INSTALLMENT, type = TransactionType.EXPENSE, amountMagnitudeCents = 30_000L,
        installments = 3, date = LocalDate(2026, 6, 10), firstSettled = true, accountId = "a", categoryId = "food",
    )

    @Test
    fun `GIVEN a pending single entry WHEN turning it into a monthly one THEN it is the first occurrence and stays pending`() =
        runTest {
            transactions.upsert(
                transaction("t2", amountCents = -5_000L, date = LocalDate(2026, 6, 20), categoryId = "food"),
            )

            val saved = convert(
                "t2",
                SeriesDraft(
                    id = "m1", kind = SeriesKind.MONTHLY, type = TransactionType.EXPENSE, amountMagnitudeCents = 5_000L,
                    date = LocalDate(2026, 6, 20), firstSettled = false, accountId = "a", categoryId = "food",
                ),
            ).value()
            complete()

            val first = transactions.get("t2")!!
            assertEquals(YearMonth(2026, 6), first.occurrenceMonth)
            assertFalse(first.settled)
            assertTrue(transactions.getBySeries("m1").size > 1)
            undoCreate(saved)
            assertEquals(listOf("t2"), transactions.observeAll().first().map { it.id })
            assertNull(transactions.get("t2")?.seriesId)
        }

    @Test
    fun `GIVEN transfers adjustments and entries of a series WHEN turning them into a series THEN it is refused`() =
        runTest {
            transactions.upsert(
                transaction(
                    "tr", type = TransactionType.TRANSFER, amountCents = -1_000L, counterAccountId = "b",
                    categoryId = null,
                ),
            )
            transactions.upsert(transaction("adj", type = TransactionType.ADJUSTMENT, amountCents = 500L, categoryId = null))
            createInstallments()

            assertEquals(FinanceError.NotEditableTransaction, convert("tr", installmentDraft().copy(id = "x")).error())
            assertEquals(FinanceError.NotEditableTransaction, convert("adj", installmentDraft().copy(id = "x")).error())
            assertEquals(
                FinanceError.NotEditableTransaction,
                convert(rows().first().id, installmentDraft().copy(id = "x")).error(),
            )
            assertEquals(FinanceError.TransactionNotFound, convert("none", installmentDraft().copy(id = "x")).error())
        }

    @Test
    fun `GIVEN a single entry WHEN its type changes THEN it is accepted`() = runTest {
        transactions.upsert(transaction("t4", amountCents = -5_000L, categoryId = "food"))

        val saved = save(
            TransactionDraft(
                id = "t4", type = TransactionType.INCOME, amountMagnitudeCents = 5_000L, date = TODAY, settled = false,
                accountId = "a", categoryId = "pay", creating = false,
            ),
        ).value()

        assertEquals(5_000L, transactions.get("t4")?.amountCents)
        assertEquals(TransactionType.INCOME, transactions.get("t4")?.type)
        undoSave(saved)
        assertEquals(-5_000L, transactions.get("t4")?.amountCents)
    }

    @Test
    fun `GIVEN a balance adjustment WHEN editing value date and description THEN they change and undo returns it`() =
        runTest {
            transactions.upsert(
                transaction(
                    "adj", type = TransactionType.ADJUSTMENT, amountCents = 500L, date = TODAY, settled = true,
                    categoryId = null,
                ),
            )
            assertEquals(500L, balance("a"))

            val saved = editAdjustment(
                AdjustmentEdit("adj", amountCents = -700L, date = LocalDate(2026, 6, 1), description = "Fix"),
            ).value()

            val changed = transactions.get("adj")!!
            assertEquals(-700L, changed.amountCents)
            assertEquals(LocalDate(2026, 6, 1), changed.date)
            assertTrue(changed.settled)
            assertEquals("Fix", changed.description)
            assertEquals(-700L, balance("a"))
            undoSave(saved)
            assertEquals(500L, balance("a"))
            assertEquals(TODAY, transactions.get("adj")?.date)
        }

    @Test
    fun `GIVEN a balance adjustment WHEN editing its type account or date in the future THEN it is refused`() = runTest {
        transactions.upsert(
            transaction(
                "adj", type = TransactionType.ADJUSTMENT, amountCents = 500L, date = TODAY, settled = true,
                categoryId = null,
            ),
        )
        val base = AdjustmentEdit("adj", amountCents = 500L, date = TODAY, description = "")

        assertEquals(
            FinanceError.AdjustmentTypeLocked,
            editAdjustment(base.copy(type = TransactionType.EXPENSE)).error(),
        )
        assertEquals(FinanceError.AdjustmentAccountLocked, editAdjustment(base.copy(accountId = "b")).error())
        assertEquals(
            FinanceError.FutureSettlement,
            editAdjustment(base.copy(date = LocalDate(2026, 7, 1))).error(),
        )
        assertEquals(FinanceError.ZeroAmount, editAdjustment(base.copy(amountCents = 0L)).error())
        assertNotNull(transactions.get("adj"))
        assertEquals(FinanceError.TransactionNotFound, editAdjustment(base.copy(id = "none")).error())
    }

    @Test
    fun `GIVEN an overdue pending installment WHEN the form marks it paid THEN it is paid on its own date`() = runTest {
        createInstallments(firstSettled = false)
        val first = rows().first()

        edit(first.id, SeriesScope.THIS_ONLY, OccurrenceEdit(settled = true)).value()

        assertEquals(first.date, rows().first().date)
        assertTrue(rows().first().settled)
    }

    @Test
    fun `GIVEN an old paid installment WHEN editing without touching the payment THEN it stays paid on its date`() =
        runTest {
            createInstallments()
            val first = rows().first().copy(settled = true)
            transactions.upsert(first)

            edit(first.id, SeriesScope.THIS_ONLY, OccurrenceEdit(amountCents = -12_000L)).value()

            assertEquals(first.date, rows().first().date)
            assertTrue(rows().first().settled)
        }

    @Test
    fun `GIVEN a pending past entry WHEN turning it into paid installments THEN the first is paid on its date`() =
        runTest {
            val date = LocalDate(2026, 6, 10)
            transactions.upsert(transaction("t1", amountCents = -30_000L, date = date, categoryId = "food"))

            convert("t1", installmentDraft()).value()

            assertEquals(date, transactions.get("t1")!!.date)
            assertTrue(transactions.get("t1")!!.settled)
        }
}
