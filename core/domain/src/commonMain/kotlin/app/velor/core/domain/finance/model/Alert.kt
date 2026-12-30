package app.velor.core.domain.finance.model

import kotlin.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

enum class AlertType { OVERDUE_PAYMENT, EXPECTED_INCOME, STATEMENT_CLOSING }

data class Alert(
    val id: String,
    val type: AlertType,
    val targetId: String,
    val day: LocalDate,
    val notifyAt: Instant,
    val read: Boolean = false,
)

data class AlertPreferences(
    val hour: Int = DEFAULT_HOUR,
    val disabledTypes: Set<AlertType> = emptySet(),
) {
    fun isEnabled(type: AlertType) = type !in disabledTypes

    companion object {
        const val DEFAULT_HOUR = 9
        val HOURS = 0..23
    }
}

data class AlertItem(
    val alertId: String,
    val type: AlertType,
    val targetId: String,
    val name: String?,
    val amountCents: Long?,
    val currency: String,
    val referenceDate: LocalDate,
    val statementMonth: YearMonth?,
    val settled: Boolean,
)

data class AlertGroup(
    val type: AlertType,
    val day: LocalDate,
    val notifyAt: Instant,
    val items: List<AlertItem>,
    val totalCents: Long?,
    val totalCurrency: String?,
)

data class AlertEntry(val item: AlertItem, val read: Boolean)

data class AlertDay(val day: LocalDate, val entries: List<AlertEntry>)

data class AlertTap(
    val userId: String,
    val type: AlertType,
    val day: LocalDate,
    val targetIds: List<String>,
)

sealed interface AlertTarget {
    data class Entry(val transactionId: String) : AlertTarget

    data class Account(val accountId: String) : AlertTarget

    data object ToResolve : AlertTarget

    data object Ledger : AlertTarget

    data object Accounts : AlertTarget
}
