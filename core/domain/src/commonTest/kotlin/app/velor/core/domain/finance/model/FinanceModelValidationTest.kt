package app.velor.core.domain.finance.model

import app.velor.core.domain.finance.NOW
import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.series
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class FinanceModelValidationTest : BaseTest() {

    private fun error(transaction: FinancialTransaction) = transaction.validated().errorOrNull()

    private fun category(name: String = "Food", sigla: String = "fo") =
        Category("c", name, sigla, CategoryFlow.EXPENSE, createdAt = NOW, updatedAt = NOW)

    @Test
    fun `GIVEN a valid expense WHEN validating THEN trims the description`() {
        val valid = transaction("t", amountCents = -100L).copy(description = "  lunch  ").validated().getOrNull()

        assertEquals("lunch", valid?.description)
    }

    @Test
    fun `GIVEN an amount WHEN validating THEN rejects zero and the wrong sign for each type`() {
        assertEquals(FinanceError.ZeroAmount, error(transaction("t", amountCents = 0L)))
        assertEquals(FinanceError.InvalidAmountSign, error(transaction("t", amountCents = 100L)))
        assertEquals(FinanceError.InvalidAmountSign, error(transaction("t", TransactionType.INCOME, -100L)))
        assertEquals(
            FinanceError.InvalidAmountSign,
            error(transaction("t", TransactionType.TRANSFER, 100L, counterAccountId = "b")),
        )
        assertNotNull(transaction("t", TransactionType.ADJUSTMENT, -100L).validated().getOrNull())
        assertNotNull(transaction("t", TransactionType.ADJUSTMENT, 100L).validated().getOrNull())
    }

    @Test
    fun `GIVEN a description WHEN validating THEN accepts 120 characters and rejects 121`() {
        assertNotNull(transaction("t").copy(description = "x".repeat(120)).validated().getOrNull())
        assertEquals(
            FinanceError.DescriptionTooLong,
            error(transaction("t").copy(description = "x".repeat(121))),
        )
        assertNotNull(transaction("t").copy(description = " ".repeat(10) + "x".repeat(120)).validated().getOrNull())
    }

    @Test
    fun `GIVEN categories WHEN validating THEN income and expense need one and the others must not have one`() {
        assertEquals(FinanceError.MissingCategory, error(transaction("t", categoryId = null)))
        assertEquals(
            FinanceError.UnexpectedCategory,
            error(transaction("t", TransactionType.ADJUSTMENT).copy(categoryId = "c")),
        )
        assertEquals(
            FinanceError.UnexpectedCategory,
            error(transaction("t", TransactionType.TRANSFER, -100L, counterAccountId = "b").copy(categoryId = "c")),
        )
    }

    @Test
    fun `GIVEN transfers WHEN validating THEN needs a different counter account and only transfers have one`() {
        assertEquals(
            FinanceError.MissingCounterAccount,
            error(transaction("t", TransactionType.TRANSFER, -100L)),
        )
        assertEquals(
            FinanceError.SameAccount,
            error(transaction("t", TransactionType.TRANSFER, -100L, counterAccountId = "a")),
        )
        assertEquals(FinanceError.UnexpectedCounterAccount, error(transaction("t", counterAccountId = "b")))
    }

    @Test
    fun `GIVEN a series paid by hand WHEN validating THEN only an installment purchase accepts it`() {
        val installments = series(kind = SeriesKind.INSTALLMENT, installments = 3).copy(autoSettle = false)
        val monthly = series().copy(autoSettle = false)

        assertEquals(FinanceResult.Success(installments), installments.validated())
        assertEquals(FinanceResult.Failure(FinanceError.InvalidSeriesLink), monthly.validated())
    }

    @Test
    fun `GIVEN installment links WHEN validating THEN needs a series an expense and a number from 1 to 99`() {
        assertEquals(FinanceError.InvalidSeriesLink, error(transaction("t", installmentNumber = 1)))
        assertEquals(
            FinanceError.InvalidSeriesLink,
            error(transaction("t", seriesId = "s", installmentNumber = 0)),
        )
        assertEquals(
            FinanceError.InvalidSeriesLink,
            error(transaction("t", seriesId = "s", installmentNumber = 100)),
        )
        assertEquals(
            FinanceError.InvalidSeriesLink,
            error(transaction("t", TransactionType.INCOME, 100L, seriesId = "s", installmentNumber = 1)),
        )
        assertEquals(
            FinanceError.InvalidSeriesLink,
            error(
                transaction(
                    "t",
                    seriesId = "s",
                    installmentNumber = 1,
                    occurrenceMonth = YearMonth(2026, 6),
                ),
            ),
        )
        assertEquals(FinanceError.InvalidSeriesLink, error(transaction("t", seriesId = "s")))
        assertNotNull(transaction("t", seriesId = "s", installmentNumber = 99).validated().getOrNull())
        assertNotNull(transaction("t", seriesId = "s", occurrenceMonth = YearMonth(2026, 6)).validated().getOrNull())
    }

    @Test
    fun `GIVEN an invalid currency WHEN validating THEN rejects it`() {
        assertEquals(FinanceError.InvalidCurrency, error(transaction("t").copy(currency = "br")))
        assertEquals(FinanceError.InvalidCurrency, error(transaction("t").copy(currency = "BRLL")))
    }

    @Test
    fun `GIVEN an account WHEN validating THEN trims the name and upper-cases the sigla`() {
        val valid = account().copy(name = "  Wallet ", sigla = " wa ").validated().getOrNull()

        assertEquals("Wallet", valid?.name)
        assertEquals("WA", valid?.sigla)
    }

    @Test
    fun `GIVEN an account WHEN validating THEN rejects bad names siglas currency and settle date`() {
        assertEquals(FinanceError.InvalidName, account().copy(name = "  ").validated().errorOrNull())
        assertEquals(FinanceError.InvalidName, account().copy(name = "x".repeat(41)).validated().errorOrNull())
        assertNotNull(account().copy(name = "x".repeat(40)).validated().getOrNull())
        assertEquals(FinanceError.InvalidSigla, account().copy(sigla = "A").validated().errorOrNull())
        assertEquals(FinanceError.InvalidSigla, account().copy(sigla = "ABC").validated().errorOrNull())
        assertEquals(FinanceError.InvalidCurrency, account().copy(currency = "usd").validated().errorOrNull())
        assertEquals(
            FinanceError.InvalidSettleFrom,
            account().copy(settleInstallmentsFrom = LocalDate(2026, 6, 2)).validated().errorOrNull(),
        )
        assertNotNull(account(settleInstallmentsFrom = LocalDate(2026, 6, 1)).validated().getOrNull())
        assertNotNull(
            account(settleInstallmentsFrom = LocalDate(2026, 6, 1), statementClosingDay = null).validated().getOrNull(),
        )
        assertEquals(FinanceError.InvalidSettleFrom, account(statementClosingDay = 10).validated().errorOrNull())
    }

    @Test
    fun `GIVEN an archived account WHEN reading its flags THEN it leaves the balance but its month flow still counts`() {
        val archived = account(archived = true)
        val outside = account(includeInTotal = false)

        assertEquals(false to true, archived.countsInBalance to archived.countsInMonthFlow)
        assertEquals(false to false, outside.countsInBalance to outside.countsInMonthFlow)
    }

    @Test
    fun `GIVEN a category WHEN validating THEN trims upper-cases the sigla and rejects bad values`() {
        assertEquals("FO", category().validated().getOrNull()?.sigla)
        assertEquals(FinanceError.InvalidName, category(name = " ").validated().errorOrNull())
        assertEquals(FinanceError.InvalidName, category(name = "x".repeat(41)).validated().errorOrNull())
        assertEquals(FinanceError.InvalidSigla, category(sigla = "F").validated().errorOrNull())
    }
}
