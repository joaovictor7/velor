package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.model.Alert
import app.velor.core.domain.finance.model.AlertPreferences
import app.velor.core.domain.finance.model.AlertTarget
import app.velor.core.domain.finance.model.AlertType
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.CategoryFlow
import app.velor.core.domain.finance.model.FinanceResult
import app.velor.core.domain.finance.model.FinancialAccount
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import app.velor.core.domain.finance.series
import app.velor.core.domain.finance.transaction
import app.velor.core.domain.finance.usecase.ReturnToStatementUseCase
import app.velor.core.domain.finance.usecase.ReturnedToStatement
import app.velor.core.domain.finance.usecase.UndoSaveTransactionUseCase
import app.velor.core.testing.finance.FakeFinanceClock
import app.velor.core.testing.finance.FakeFinancialAccountRepository
import app.velor.core.testing.finance.FakeFinancialTransactionRepository
import app.velor.core.testing.finance.FakeTransactionSeriesRepository
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.YearMonth

class AlertPlanningTest {

    private fun ledger(
        transactions: List<FinancialTransaction> = emptyList(),
        accounts: List<FinancialAccount> = listOf(account()),
        today: LocalDate = TODAY,
    ) = Ledger(accounts, transactions, today)

    private fun Ledger.planned(preferences: AlertPreferences = AlertPreferences()) =
        plannedAlerts(preferences, TimeZone.UTC)

    private fun Ledger.overdue() = planned().filter { it.type == AlertType.OVERDUE_PAYMENT }

    private fun expense(id: String, date: LocalDate = TODAY) = transaction(id, date = date)

    private fun income(id: String, date: LocalDate = TODAY) =
        transaction(id, type = TransactionType.INCOME, amountCents = 2_000L, date = date)

    private fun alert(type: AlertType, targetId: String, day: LocalDate) = Alert(
        id = "${type.name}:$targetId:$day",
        type = type,
        targetId = targetId,
        day = day,
        notifyAt = Instant.parse("${day}T09:00:00Z"),
    )

    private fun category(id: String, name: String) =
        Category(id, name, "CA", CategoryFlow.EXPENSE, createdAt = NOW, updatedAt = NOW)

    @Test
    fun `GIVEN a pending expense and income WHEN planning THEN expense warns the next day and income on the day`() {
        val alerts = ledger(
            listOf(expense("e", LocalDate(2026, 6, 20)), income("i", LocalDate(2026, 6, 20))),
        ).planned()

        assertEquals(
            listOf(
                "EXPECTED_INCOME:i:2026-06-20" to Instant.parse("2026-06-20T09:00:00Z"),
                "OVERDUE_PAYMENT:e:2026-06-21" to Instant.parse("2026-06-21T09:00:00Z"),
            ),
            alerts.map { it.id to it.notifyAt },
        )
    }

    @Test
    fun `GIVEN a chosen hour WHEN planning THEN the instant uses it in the given time zone`() {
        val alerts = ledger(listOf(income("i"))).plannedAlerts(AlertPreferences(hour = 18), TimeZone.of("UTC-03:00"))

        assertEquals(Instant.parse("2026-06-15T21:00:00Z"), alerts.single().notifyAt)
    }

    @Test
    fun `GIVEN a closing day WHEN planning THEN warns on the eve of each closing inside the horizon`() {
        val alerts = ledger(accounts = listOf(account(statementClosingDay = 20))).planned()

        assertEquals(listOf(LocalDate(2026, 6, 19), LocalDate(2026, 7, 19)), alerts.map { it.day })
        assertTrue(alerts.all { it.type == AlertType.STATEMENT_CLOSING && it.targetId == "a" })
    }

    @Test
    fun `GIVEN closing day 1 WHEN planning THEN warns on the last day of the previous month`() {
        val alerts = ledger(accounts = listOf(account(statementClosingDay = 1))).planned()

        assertEquals(listOf(LocalDate(2026, 6, 30), LocalDate(2026, 7, 31)), alerts.map { it.day })
    }

    @Test
    fun `GIVEN closing day 31 WHEN months are shorter THEN warns on the eve of their last day`() {
        val alerts = ledger(
            accounts = listOf(account(statementClosingDay = 31)),
            today = LocalDate(2026, 1, 1),
        ).planned()

        assertEquals(listOf(LocalDate(2026, 1, 30), LocalDate(2026, 2, 27)), alerts.map { it.day })
    }

    @Test
    fun `GIVEN an archived account WHEN planning THEN its statement does not warn but its entries do`() {
        val alerts = ledger(
            listOf(expense("e")),
            accounts = listOf(account(statementClosingDay = 20, archived = true)),
        ).planned()

        assertEquals(listOf("OVERDUE_PAYMENT:e:2026-06-16"), alerts.map { it.id })
    }

    @Test
    fun `GIVEN entries around the horizon WHEN planning THEN only days from today to sixty ahead stay`() {
        val alerts = ledger(
            listOf(
                income("past", LocalDate(2026, 6, 14)),
                income("today", TODAY),
                income("last", LocalDate(2026, 8, 14)),
                income("beyond", LocalDate(2026, 8, 15)),
                expense("yesterday", LocalDate(2026, 6, 14)),
                expense("older", LocalDate(2026, 6, 13)),
                expense("overflow", LocalDate(2026, 8, 14)),
            ),
        ).planned()

        assertEquals(setOf("today", "last", "yesterday"), alerts.map { it.targetId }.toSet())
    }

    @Test
    fun `GIVEN a disabled type WHEN planning THEN leaves it out`() {
        val alerts = ledger(
            listOf(expense("e"), income("i")),
            accounts = listOf(account(statementClosingDay = 20)),
        ).planned(AlertPreferences(disabledTypes = setOf(AlertType.OVERDUE_PAYMENT, AlertType.STATEMENT_CLOSING)))

        assertEquals(listOf("i"), alerts.map { it.targetId })
    }

    @Test
    fun `GIVEN transfers adjustments and paid entries WHEN planning THEN none warns`() {
        val alerts = ledger(
            listOf(
                transaction("t", type = TransactionType.TRANSFER, counterAccountId = "b"),
                transaction("j", type = TransactionType.ADJUSTMENT),
                transaction("p", settled = true),
                transaction("orphan", accountId = "gone"),
            ),
        ).planned()

        assertTrue(alerts.isEmpty())
    }

    @Test
    fun `GIVEN installments on an account that settles them WHEN planning THEN those on a statement do not warn`() {
        val settling = account(settleInstallmentsFrom = LocalDate(2026, 6, 1), statementClosingDay = 28)
        val installments = listOf(LocalDate(2026, 6, 20), LocalDate(2026, 7, 20)).mapIndexed { index, date ->
            transaction("p$index", date = date, installmentNumber = index + 1, seriesId = "s")
        }

        assertTrue(ledger(installments, listOf(settling)).overdue().isEmpty())
    }

    @Test
    fun `GIVEN an installment waiting for a statement that closes later WHEN its date passed THEN it does not warn`() {
        val settling = account(settleInstallmentsFrom = LocalDate(2026, 6, 1), statementClosingDay = 28)
        val waiting = transaction("p", date = LocalDate(2026, 6, 14), installmentNumber = 1, seriesId = "s")

        assertTrue(ledger(listOf(waiting), listOf(settling)).overdue().isEmpty())
    }

    @Test
    fun `GIVEN an account that settles without a closing day WHEN planning THEN its installment warns`() {
        val withoutDay = account(settleInstallmentsFrom = LocalDate(2026, 6, 1), statementClosingDay = null)
        val pending = transaction("p", date = LocalDate(2026, 6, 20), installmentNumber = 1, seriesId = "s")

        val days = ledger(listOf(pending), listOf(withoutDay)).overdue().map { it.day }

        assertEquals(listOf(LocalDate(2026, 6, 21)), days)
    }

    @Test
    fun `GIVEN an installment paid by hand WHEN planning THEN it warns`() {
        val settling = account(settleInstallmentsFrom = LocalDate(2026, 6, 1), statementClosingDay = 28)
        val byHand = transaction("p", installmentNumber = 1, seriesId = "s", autoSettle = false)

        assertEquals(listOf("p"), ledger(listOf(byHand), listOf(settling)).overdue().map { it.targetId })
    }

    @Test
    fun `GIVEN a purchase on the next statement WHEN the account does not settle THEN warns after its month ends`() {
        val next = transaction("n", date = LocalDate(2026, 6, 25), onNextStatement = true)

        assertEquals(listOf(LocalDate(2026, 8, 1)), ledger(listOf(next)).planned().map { it.day })
    }

    @Test
    fun `GIVEN an installment on the next statement of a settling account WHEN planning THEN it does not warn`() {
        val settling = account(settleInstallmentsFrom = LocalDate(2026, 1, 1), statementClosingDay = 28)
        val next = transaction(
            "n",
            date = LocalDate(2026, 6, 25),
            onNextStatement = true,
            installmentNumber = 1,
            seriesId = "s",
        )

        assertTrue(ledger(listOf(next), listOf(settling)).overdue().isEmpty())
    }

    @Test
    fun `GIVEN entries of each kind WHEN building items THEN carries name amount currency and reference date`() {
        val ledger = ledger(
            listOf(
                expense("named").copy(description = "Rent"),
                expense("category"),
                expense("nameless").copy(categoryId = null),
            ),
            accounts = listOf(account(currency = "USD", statementClosingDay = 20)),
        )
        val alerts = listOf("named", "category", "nameless").map {
            alert(AlertType.OVERDUE_PAYMENT, it, LocalDate(2026, 6, 16))
        } + alert(AlertType.STATEMENT_CLOSING, "a", LocalDate(2026, 6, 19))

        val items = ledger.alertItems(alerts, listOf(category("c", "Home")), hideValues = false)

        assertEquals(listOf("Rent", "Home", null, "Account a"), items.map { it.name })
        assertEquals(listOf(-1_000L, -1_000L, -1_000L, null), items.map { it.amountCents })
        assertEquals(setOf("USD"), items.map { it.currency }.toSet())
        assertEquals(listOf(TODAY, TODAY, TODAY, LocalDate(2026, 6, 20)), items.map { it.referenceDate })
        assertTrue(items.none { it.settled })
    }

    @Test
    fun `GIVEN hidden values WHEN building items and groups THEN no amount or total goes out`() {
        val ledger = ledger(listOf(expense("e")))
        val alerts = listOf(alert(AlertType.OVERDUE_PAYMENT, "e", LocalDate(2026, 6, 16)))

        assertNull(ledger.alertItems(alerts, emptyList(), hideValues = true).single().amountCents)
        val group = ledger.alertGroups(alerts, emptyList(), hideValues = true).single()
        assertNull(group.totalCents)
        assertNull(group.totalCurrency)
    }

    @Test
    fun `GIVEN deleted or retyped targets WHEN building items THEN they are left out`() {
        val ledger = ledger(listOf(income("retyped")))
        val alerts = listOf(
            alert(AlertType.OVERDUE_PAYMENT, "deleted", TODAY),
            alert(AlertType.OVERDUE_PAYMENT, "retyped", TODAY),
            alert(AlertType.STATEMENT_CLOSING, "gone", TODAY),
        )

        assertTrue(ledger.alertItems(alerts, emptyList(), hideValues = false).isEmpty())
    }

    @Test
    fun `GIVEN a pending entry whose date moved WHEN building items THEN only the alert of the current day shows`() {
        val ledger = ledger(listOf(expense("e", LocalDate(2026, 6, 18))))
        val alerts = listOf(
            alert(AlertType.OVERDUE_PAYMENT, "e", LocalDate(2026, 6, 11)),
            alert(AlertType.OVERDUE_PAYMENT, "e", LocalDate(2026, 6, 19)),
        )

        val items = ledger.alertItems(alerts, emptyList(), hideValues = false)

        assertEquals(listOf("OVERDUE_PAYMENT:e:2026-06-19"), items.map { it.alertId })
    }

    @Test
    fun `GIVEN a paid entry whose date moved WHEN building items THEN it still shows as settled`() {
        val ledger = ledger(listOf(transaction("e", date = LocalDate(2026, 6, 18), settled = true)))
        val alerts = listOf(alert(AlertType.OVERDUE_PAYMENT, "e", LocalDate(2026, 6, 11)))

        assertTrue(ledger.alertItems(alerts, emptyList(), hideValues = false).single().settled)
    }

    @Test
    fun `GIVEN a purchase on the next statement WHEN building items THEN tells the statement month`() {
        val ledger = ledger(listOf(transaction("n", date = LocalDate(2026, 5, 25), onNextStatement = true)))
        val alerts = listOf(alert(AlertType.OVERDUE_PAYMENT, "n", LocalDate(2026, 7, 1)))

        val item = ledger.alertItems(alerts, emptyList(), hideValues = false).single()

        assertEquals(YearMonth(2026, 6), item.statementMonth)
        assertEquals(LocalDate(2026, 6, 30), item.referenceDate)
    }

    @Test
    fun `GIVEN alerts of the same type and day WHEN grouping THEN they join with the total and earliest instant`() {
        val ledger = ledger(listOf(expense("x"), expense("y"), income("i")))
        val day = LocalDate(2026, 6, 16)
        val alerts = listOf(
            alert(AlertType.OVERDUE_PAYMENT, "x", day),
            alert(AlertType.OVERDUE_PAYMENT, "y", day).copy(notifyAt = Instant.parse("2026-06-16T08:00:00Z")),
            alert(AlertType.EXPECTED_INCOME, "i", TODAY),
        )

        val groups = ledger.alertGroups(alerts, emptyList(), hideValues = false)

        assertEquals(listOf(AlertType.EXPECTED_INCOME, AlertType.OVERDUE_PAYMENT), groups.map { it.type })
        val overdue = groups.last()
        assertEquals(2, overdue.items.size)
        assertEquals(-2_000L, overdue.totalCents)
        assertEquals("BRL", overdue.totalCurrency)
        assertEquals(Instant.parse("2026-06-16T08:00:00Z"), overdue.notifyAt)
    }

    @Test
    fun `GIVEN several currencies WHEN grouping THEN there is no total`() {
        val ledger = ledger(
            listOf(expense("x"), expense("y").copy(accountId = "u")),
            accounts = listOf(account(), account("u", currency = "USD")),
        )
        val day = LocalDate(2026, 6, 16)
        val alerts = listOf("x", "y").map { alert(AlertType.OVERDUE_PAYMENT, it, day) }

        val group = ledger.alertGroups(alerts, emptyList(), hideValues = false).single()

        assertNull(group.totalCents)
        assertNull(group.totalCurrency)
    }

    @Test
    fun `GIVEN each tap WHEN resolving the target THEN goes to the screen that fits`() {
        val ledger = ledger(listOf(expense("e")))

        assertEquals(AlertTarget.Entry("e"), ledger.alertTarget(AlertType.OVERDUE_PAYMENT, listOf("e")))
        assertEquals(AlertTarget.Ledger, ledger.alertTarget(AlertType.EXPECTED_INCOME, listOf("gone")))
        assertEquals(AlertTarget.ToResolve, ledger.alertTarget(AlertType.OVERDUE_PAYMENT, listOf("e", "f")))
        assertEquals(AlertTarget.Account("a"), ledger.alertTarget(AlertType.STATEMENT_CLOSING, listOf("a")))
        assertEquals(AlertTarget.Accounts, ledger.alertTarget(AlertType.STATEMENT_CLOSING, listOf("a", "b")))
        assertEquals(AlertTarget.Accounts, ledger.alertTarget(AlertType.STATEMENT_CLOSING, listOf("gone")))
    }

    @Test
    fun `GIVEN an installment off the statement WHEN returned and undone THEN the overdue warning follows`() = runTest {
        val card = account(settleInstallmentsFrom = LocalDate(2026, 6, 1), statementClosingDay = 25)
        val off = transaction(
            "p",
            date = LocalDate(2026, 6, 20),
            seriesId = "s",
            installmentNumber = 1,
            autoSettle = false,
        )
        val transactions = FakeFinancialTransactionRepository(listOf(off))
        val clock = FakeFinanceClock(today = TODAY, now = NOW)
        val returnToStatement = ReturnToStatementUseCase(
            transactions,
            FakeFinancialAccountRepository(listOf(card)),
            FakeTransactionSeriesRepository(listOf(series().copy(autoSettle = true))),
            clock,
        )
        suspend fun warnings() =
            ledger(listOf(transactions.get("p")!!), listOf(card)).overdue().map { it.id }

        assertEquals(listOf("OVERDUE_PAYMENT:p:2026-06-21"), warnings())

        val returned = assertIs<FinanceResult.Success<ReturnedToStatement>>(returnToStatement("p"))
        assertEquals(emptyList(), warnings())

        UndoSaveTransactionUseCase(transactions, clock)(returned.value.saved)
        assertEquals(listOf("OVERDUE_PAYMENT:p:2026-06-21"), warnings())
    }
}
