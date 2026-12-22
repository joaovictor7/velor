package app.velor.core.domain.finance.rule

import kotlin.test.assertNull
import app.velor.core.domain.finance.TODAY
import app.velor.core.domain.finance.transaction
import app.velor.core.testing.BaseTest
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals

class PaymentDatesTest : BaseTest() {

    @Test
    fun `GIVEN a date in the middle of a month WHEN paying at the month start THEN it is day 1 of that month`() {
        assertEquals(LocalDate(2026, 4, 1), paymentDateAtMonthStart(LocalDate(2026, 4, 20)))
        assertEquals(LocalDate(2026, 4, 1), paymentDateAtMonthStart(LocalDate(2026, 4, 1)))
    }

    @Test
    fun `GIVEN a date in the middle of a month WHEN paying on its own date THEN it is the same date`() {
        assertEquals(LocalDate(2026, 4, 20), paymentDateOnOwnDate(LocalDate(2026, 4, 20)))
    }

    @Test
    fun `GIVEN an installment paid at the month start WHEN its date changes THEN the payment stays`() {
        val date = LocalDate(2026, 4, 20)
        val stored = transaction("t", date = date, settledOn = paymentDateAtMonthStart(date))

        assertEquals(LocalDate(2026, 4, 1), settledOnForEntry(true, LocalDate(2026, 4, 25), TODAY, stored))
    }

    @Test
    fun `GIVEN an installment paid on its own date WHEN its date changes THEN the payment follows`() {
        val date = LocalDate(2026, 4, 20)
        val stored = transaction("t", date = date, settledOn = paymentDateOnOwnDate(date))

        assertEquals(LocalDate(2026, 4, 25), settledOnForEntry(true, LocalDate(2026, 4, 25), TODAY, stored))
    }

    @Test
    fun `GIVEN a new or pending entry WHEN paid THEN an installment keeps its date and the others follow today`() {
        val past = LocalDate(2026, 4, 20)
        val future = LocalDate(2026, 8, 20)
        listOf(past, TODAY, future).forEach { date ->
            val pending = transaction("t", date = date)

            assertEquals(date, settledOnForEntry(true, date, TODAY, null, installment = true))
            assertEquals(date, settledOnForEntry(true, date, TODAY, pending, installment = true))
            assertEquals(minOf(date, TODAY), settledOnForEntry(true, date, TODAY, null, installment = false))
            assertEquals(TODAY, settledOnForEntry(true, date, TODAY, pending, installment = false))
            assertNull(settledOnForEntry(false, date, TODAY, pending, installment = true))
        }
    }

    @Test
    fun `GIVEN a payment apart from the date WHEN saved as paid THEN it is kept`() {
        val stored = transaction("t", date = LocalDate(2026, 4, 20), settledOn = LocalDate(2026, 4, 2))

        listOf(true, false).forEach { installment ->
            assertEquals(
                LocalDate(2026, 4, 2),
                settledOnForEntry(true, LocalDate(2026, 4, 25), TODAY, stored, installment),
            )
        }
    }

    @Test
    fun `GIVEN a stored installment WHEN nothing else is said THEN it is treated as one`() {
        val date = LocalDate(2026, 8, 20)
        val stored = transaction("t", date = date, seriesId = "s", installmentNumber = 2)

        assertEquals(date, settledOnForEntry(true, date, TODAY, stored))
    }
}
