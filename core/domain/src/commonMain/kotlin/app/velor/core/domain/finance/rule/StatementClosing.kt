package app.velor.core.domain.finance.rule

import kotlinx.datetime.LocalDate
import kotlinx.datetime.yearMonth

/**
 * Whether a purchase made on [purchase] enters the statement of its own month for a statement that closes on
 * [closingDay]: only a purchase before the closing day does, one made on the closing day already goes to the next
 * statement. A month shorter than the day closes on its last day.
 */
fun purchaseEntersStatementOfItsMonth(closingDay: Int, purchase: LocalDate): Boolean =
    purchase.day < dateInMonth(purchase.yearMonth, closingDay).day
