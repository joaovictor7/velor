package app.velor.core.domain.finance.model

import app.velor.core.domain.finance.account
import app.velor.core.domain.finance.rule.counterAmountError
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CounterAmountValidationTest : BaseTest() {

    private val reais = account("brl")
    private val dollars = account("usd", currency = "USD")
    private val otherReais = account("brl2")

    private fun transfer(counterAmount: Long?) = transaction(
        "t",
        type = TransactionType.TRANSFER,
        amountCents = -1_000L,
        accountId = "brl",
        counterAccountId = "usd",
        counterAmountCents = counterAmount,
    )

    @Test
    fun `GIVEN a transfer WHEN validating the model THEN a positive destination amount is accepted`() {
        assertNotNull(transfer(200L).validated().getOrNull())
        assertNotNull(transfer(null).validated().getOrNull())
    }

    @Test
    fun `GIVEN a destination amount at or below zero WHEN validating THEN it is invalid`() {
        assertEquals(FinanceError.InvalidCounterAmount, transfer(0L).validated().errorOrNull())
        assertEquals(FinanceError.InvalidCounterAmount, transfer(-5L).validated().errorOrNull())
    }

    @Test
    fun `GIVEN a destination amount outside a transfer WHEN validating THEN it is refused`() {
        assertEquals(
            FinanceError.UnexpectedCounterAmount,
            transaction("t").copy(counterAmountCents = 100L).validated().errorOrNull(),
        )
    }

    @Test
    fun `GIVEN a transfer WHEN reading the destination effect THEN it is the amount or the origin one`() {
        assertEquals(200L, transfer(200L).counterEffectCents)
        assertEquals(1_000L, transfer(null).counterEffectCents)
    }

    @Test
    fun `GIVEN accounts of different currencies WHEN checking the amount THEN it is required and positive`() {
        assertEquals(FinanceError.MissingCounterAmount, transfer(null).counterAmountError(reais, dollars))
        assertEquals(FinanceError.InvalidCounterAmount, transfer(0L).counterAmountError(reais, dollars))
        assertNull(transfer(200L).counterAmountError(reais, dollars))
    }

    @Test
    fun `GIVEN accounts of the same currency WHEN checking the destination amount THEN it must be absent`() {
        assertNull(transfer(null).counterAmountError(reais, otherReais))
        assertEquals(FinanceError.UnexpectedCounterAmount, transfer(200L).counterAmountError(reais, otherReais))
    }

    @Test
    fun `GIVEN an entry that is not a transfer WHEN checking the destination amount THEN it must be absent`() {
        val expense = transaction("e").copy(counterAmountCents = 10L)

        assertEquals(FinanceError.UnexpectedCounterAmount, expense.counterAmountError(reais, null))
        assertNull(transaction("e").counterAmountError(reais, null))
    }

    @Test
    fun `GIVEN the supported currencies WHEN checking codes THEN the eight are accepted and others are not`() {
        assertEquals(listOf("BRL", "USD", "EUR", "GBP", "CAD", "AUD", "CHF", "ARS"), SupportedCurrencies.codes)
        assertTrue(SupportedCurrencies.isSupported("CHF"))
        assertFalse(SupportedCurrencies.isSupported("JPY"))
        assertFalse(SupportedCurrencies.isSupported("brl"))
        assertEquals(FinanceLimits.DEFAULT_CURRENCY, "BRL")
    }
}
