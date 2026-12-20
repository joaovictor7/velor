package app.velor.core.domain.finance.rule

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
}
