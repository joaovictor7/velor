package app.velor.core.domain.finance.usecase

import kotlinx.datetime.plus
import kotlinx.datetime.DateTimeUnit
import app.velor.core.domain.finance.rule.SeriesWrite
import app.velor.core.domain.finance.model.TransactionSeries
import app.velor.core.domain.finance.model.SeriesKind
import app.velor.core.domain.finance.FakeIdGenerator
import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.AccountDraft
import app.velor.core.domain.finance.model.AccountKind
import app.velor.core.domain.finance.model.FinanceError
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeLedgerReadingRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant

class AccountUseCasesTest {

    private val accounts = FakeFinancialAccountRepository()
    private val transactions = FakeFinancialTransactionRepository()
    private val series = FakeTransactionSeriesRepository()
    private val clock = FakeFinanceClock(today = TODAY, now = NOW)
    private val ids = FakeIdGenerator()

    private val save = SaveAccountUseCase(accounts, transactions, clock, ids)
    private val delete = DeleteAccountUseCase(accounts, transactions, series, clock)
    private val adjust = AdjustAccountBalanceUseCase(accounts, transactions, clock, ids)
    private val observeLedger = ObserveLedgerUseCase(
        FakeLedgerReadingRepository(accounts, transactions),
        clock,
        Dispatchers.Unconfined,
    )

    private fun draft(
        id: String? = null,
        name: String = " Itau ",
        sigla: String = "it",
        statementClosingDay: Int? = null,
        institutionIspb: String? = null,
    ) = AccountDraft(
        id = id,
        name = name,
        sigla = sigla,
        kind = AccountKind.CHECKING,
        openingBalanceCents = 12_345L,
        openingDate = LocalDate(2026, 1, 1),
        includeInTotal = true,
        statementClosingDay = statementClosingDay,
        institutionIspb = institutionIspb,
    )

    @Test
    fun `GIVEN a draft without id WHEN saving THEN a new account is created trimmed and in upper case`() = runTest {
        val result = save(draft())

        val saved = assertIs<FinanceResult.Success<FinancialAccount>>(result).value
        assertEquals(1, accounts.stored.size)
        val stored = accounts.stored.single()
        assertEquals(saved, stored)
        assertEquals("id-1", stored.id)
        assertEquals("Itau", stored.name)
        assertEquals("IT", stored.sigla)
        assertEquals(12_345L, stored.openingBalanceCents)
        assertEquals(NOW, stored.createdAt)
    }

    @Test
    fun `GIVEN an invalid draft WHEN saving THEN the error comes back and nothing is written`() = runTest {
        assertEquals(FinanceError.InvalidName, save(draft(name = "  ")).errorOrNull())
        assertEquals(FinanceError.InvalidSigla, save(draft(sigla = "I")).errorOrNull())
        assertEquals(FinanceError.InvalidInstitution, save(draft(institutionIspb = "123")).errorOrNull())
        assertTrue(accounts.stored.isEmpty())
    }

    @Test
    fun `GIVEN a stored account WHEN saving its id THEN it is updated keeping creation date and archive`() = runTest {
        val archivedAt = NOW
        accounts.upsert(account("a").copy(archivedAt = archivedAt))
        clock.now = Instant.fromEpochSeconds(1_800_000_000)

        save(draft(id = "a", name = "Novo nome"))

        val stored = accounts.get("a")!!
        assertEquals("Novo nome", stored.name)
        assertEquals(archivedAt, stored.archivedAt)
        assertEquals(NOW, stored.createdAt)
        assertEquals(clock.now, stored.updatedAt)
        assertEquals(1, accounts.stored.size)
    }

    @Test
    fun `GIVEN the option off WHEN turning it on THEN it starts at the first day of the current month`() = runTest {
        accounts.upsert(account("a"))

        save(draft(id = "a", statementClosingDay = 31))

        assertEquals(LocalDate(2026, 6, 1), accounts.get("a")!!.settleInstallmentsFrom)
    }

    @Test
    fun `GIVEN the option already on WHEN saving it on again THEN the starting month does not move`() = runTest {
        accounts.upsert(account("a", settleInstallmentsFrom = LocalDate(2026, 3, 1)))
        clock.today = LocalDate(2026, 9, 20)

        save(draft(id = "a", statementClosingDay = 31))

        assertEquals(LocalDate(2026, 3, 1), accounts.get("a")!!.settleInstallmentsFrom)
    }

    @Test
    fun `GIVEN the option on without a day WHEN saving with no day THEN it stays on`() = runTest {
        accounts.upsert(account("a", settleInstallmentsFrom = LocalDate(2026, 3, 1), statementClosingDay = null))

        save(draft(id = "a", name = "Renamed"))

        val stored = accounts.get("a")!!
        assertEquals("Renamed", stored.name)
        assertEquals(LocalDate(2026, 3, 1), stored.settleInstallmentsFrom)
        assertNull(stored.statementClosingDay)
    }

    @Test
    fun `GIVEN the option on with installments on the statement WHEN turning it off THEN they get a payment date`() =
        runTest {
            accounts.upsert(account("a", settleInstallmentsFrom = LocalDate(2026, 5, 1)))
            transactions.upsert(
                transaction(
                    "p1",
                    amountCents = -5_000L,
                    date = LocalDate(2026, 5, 20),
                    installmentNumber = 1,
                ),
            )

            save(draft(id = "a"))

            assertNull(accounts.get("a")!!.settleInstallmentsFrom)
            assertEquals(listOf("p1"), accounts.settledInstallments.map { it.id })
            assertEquals(LocalDate(2026, 5, 20), accounts.settledInstallments.single().date)
            assertTrue(accounts.settledInstallments.single().settled)
        }

    @Test
    fun `GIVEN an account without transactions WHEN deleting THEN it is deleted and can be restored`() = runTest {
        accounts.upsert(account("a"))

        assertTrue(delete("a"))
        assertTrue(accounts.stored.isEmpty())

        accounts.restore("a", NOW)
        assertEquals(1, accounts.stored.size)
    }

    @Test
    fun `GIVEN an account with a transaction WHEN deleting THEN nothing is deleted`() = runTest {
        accounts.upsert(account("a"))
        transactions.upsert(transaction("t", settled = true))

        assertFalse(delete("a"))
        assertEquals(1, accounts.stored.size)
    }

    @Test
    fun `GIVEN an account that is only the destination of a transfer WHEN deleting THEN it is blocked`() = runTest {
        accounts.upsert(account("a"))
        accounts.upsert(account("b"))
        transactions.upsert(
            transaction(
                "t",
                type = TransactionType.TRANSFER,
                accountId = "b",
                counterAccountId = "a",
                categoryId = null,
            ),
        )

        assertFalse(delete("a"))
    }

    @Test
    fun `GIVEN a balance below the real one WHEN adjusting THEN a settled adjustment of the difference is written`() =
        runTest {
            accounts.upsert(account("a", openingBalanceCents = 10_000L))

            val result = adjust("a", 15_000L)

            val adjustment = assertIs<FinanceResult.Success<FinancialTransaction>>(result).value
            assertEquals(TransactionType.ADJUSTMENT, adjustment.type)
            assertEquals(5_000L, adjustment.amountCents)
            assertEquals(TODAY, adjustment.date)
            assertTrue(adjustment.settled)
            assertEquals(adjustment, transactions.stored.single())
        }

    @Test
    fun `GIVEN a balance above the real one WHEN adjusting THEN the adjustment is negative`() = runTest {
        accounts.upsert(account("a", openingBalanceCents = 10_000L))

        adjust("a", -2_000L)

        assertEquals(-12_000L, transactions.stored.single().amountCents)
    }

    @Test
    fun `GIVEN a real balance equal to the current one WHEN adjusting THEN it fails and writes nothing`() = runTest {
        accounts.upsert(account("a", openingBalanceCents = 10_000L))

        assertEquals(FinanceError.NoBalanceDifference, adjust("a", 10_000L).errorOrNull())
        assertTrue(transactions.stored.isEmpty())
    }

    @Test
    fun `GIVEN an unknown account WHEN adjusting THEN it fails with account not found`() = runTest {
        assertEquals(FinanceError.AccountNotFound, adjust("missing", 1L).errorOrNull())
    }

    @Test
    fun `GIVEN the ledger observed WHEN accounts and transactions change THEN it is renewed as of today`() = runTest {
        accounts.upsert(account("a", openingBalanceCents = 1_000L))

        val first = observeLedger().first()
        assertEquals(TODAY, first.today)
        assertEquals(1_000L, first.balance("a"))

        transactions.upsert(transaction("t", amountCents = -300L, settled = true))
        assertEquals(700L, observeLedger().first().balance("a"))
    }

    @Test
    fun `GIVEN a deleted account or transaction WHEN observing THEN the ledger leaves them out`() = runTest {
        accounts.upsert(account("a"))
        accounts.upsert(account("b"))
        transactions.upsert(transaction("t", accountId = "b", settled = true))
        accounts.delete("a", NOW)
        transactions.delete("t", NOW)

        val ledger = observeLedger().first()

        assertEquals(listOf("b"), ledger.accounts.map { it.id })
        assertTrue(ledger.transactions.isEmpty())
    }

    @Test
    fun `GIVEN an account with a series WHEN deleting THEN it is blocked`() = runTest {
        accounts.upsert(account("a"))
        series.apply(
            SeriesWrite(
                series = TransactionSeries(
                    id = "s", kind = SeriesKind.MONTHLY, accountId = "a", categoryId = "c", amountCents = 1_000L,
                    startDate = TODAY, createdAt = NOW, updatedAt = NOW,
                ),
                at = NOW,
            ),
        )

        assertFalse(delete("a"))
        assertEquals(listOf("a"), accounts.stored.map { it.id })
    }

    @Test
    fun `GIVEN a draft that edits a deleted account WHEN saving THEN it fails with account not found`() = runTest {
        accounts.upsert(account("a"))
        accounts.delete("a", NOW)

        val result = save(draft(id = "a", name = "Itau", sigla = "IT").copy(creating = false))

        assertEquals(FinanceError.AccountNotFound, assertIs<FinanceResult.Failure>(result).error)
        assertTrue(accounts.stored.isEmpty())
    }

    @Test
    fun `GIVEN a draft that creates with its own id WHEN saving twice THEN a single account exists`() = runTest {
        val created = draft(id = "form-id").copy(creating = true)

        save(created)
        save(created)

        assertEquals(listOf("form-id"), accounts.stored.map { it.id })
    }

    @Test
    fun `GIVEN an investment account WHEN saving it with a closing day THEN the statement is stored`() =
        runTest {
            val result = save(draft(statementClosingDay = 31).copy(kind = AccountKind.INVESTMENT))

            val saved = assertIs<FinanceResult.Success<FinancialAccount>>(result).value
            assertEquals(31, saved.statementClosingDay)
            assertEquals(LocalDate(2026, 6, 1), saved.settleInstallmentsFrom)
        }

    @Test
    fun `GIVEN the date moves past midnight WHEN observing THEN the ledger is renewed with the new today`() =
        runTest {
            accounts.upsert(account("a"))
            val first = observeLedger().first()
            assertEquals(TODAY, first.today)

            clock.today = TODAY.plus(1, DateTimeUnit.DAY)

            assertEquals(TODAY.plus(1, DateTimeUnit.DAY), observeLedger().first().today)
        }

    @Test
    fun `GIVEN the option on without a day WHEN informing the day THEN it starts at the current month`() = runTest {
        accounts.upsert(account("a", settleInstallmentsFrom = LocalDate(2026, 3, 1), statementClosingDay = null))

        save(draft(id = "a", statementClosingDay = 20))

        val stored = accounts.get("a")!!
        assertEquals(LocalDate(2026, 6, 1), stored.settleInstallmentsFrom)
        assertEquals(20, stored.statementClosingDay)
    }
}
