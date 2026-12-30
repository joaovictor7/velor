package app.velor.core.domain.finance.rule

import app.velor.core.domain.finance.model.Alert
import app.velor.core.domain.finance.model.AlertGroup
import app.velor.core.domain.finance.model.AlertItem
import app.velor.core.domain.finance.model.AlertPreferences
import app.velor.core.domain.finance.model.AlertTarget
import app.velor.core.domain.finance.model.AlertType
import app.velor.core.domain.finance.model.Category
import app.velor.core.domain.finance.model.FinancialTransaction
import app.velor.core.domain.finance.model.TransactionType
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.LocalTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.minus
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.yearMonth

const val ALERT_HORIZON_DAYS = 60

fun Ledger.plannedAlerts(preferences: AlertPreferences, timeZone: TimeZone): List<Alert> {
    val days = today..today.plus(ALERT_HORIZON_DAYS, DateTimeUnit.DAY)
    return (transactionAlertDays(days) + statementAlertDays(days))
        .filter { (type, _, day) -> preferences.isEnabled(type) && day in days }
        .map { (type, targetId, day) ->
            Alert(
                id = "${type.name}:$targetId:$day",
                type = type,
                targetId = targetId,
                day = day,
                notifyAt = LocalDateTime(day, LocalTime(preferences.hour, 0)).toInstant(timeZone),
            )
        }
        .sortedWith(compareBy({ it.notifyAt }, { it.id }))
}

private fun Ledger.transactionAlertDays(days: ClosedRange<LocalDate>): List<Triple<AlertType, String, LocalDate>> {
    val accountsById = accounts.associateBy { it.id }
    return transactions.mapNotNull { transaction ->
        val type = transaction.alertType() ?: return@mapNotNull null
        val account = accountsById[transaction.accountId] ?: return@mapNotNull null
        val day = alertDay(transaction, type)
        val settledByThen = day in days &&
            (transaction.settled || isOnStatement(transaction, account, day))
        if (settledByThen) null else Triple(type, transaction.id, day)
    }
}

private fun Ledger.statementAlertDays(days: ClosedRange<LocalDate>): List<Triple<AlertType, String, LocalDate>> {
    val lastMonth = days.endInclusive.plus(1, DateTimeUnit.DAY).yearMonth
    val months = generateSequence(today.yearMonth) { it.plus(1, DateTimeUnit.MONTH) }
        .takeWhile { it <= lastMonth }
        .toList()
    return accounts.filter { !it.isArchived }.flatMap { account ->
        val closingDay = account.statementClosingDay ?: return@flatMap emptyList()
        months.map { month ->
            val day = dateInMonth(month, closingDay).minus(1, DateTimeUnit.DAY)
            Triple(AlertType.STATEMENT_CLOSING, account.id, day)
        }
    }
}

private fun Ledger.alertDay(transaction: FinancialTransaction, type: AlertType): LocalDate {
    val due = dueDate(transaction)
    return if (type == AlertType.OVERDUE_PAYMENT) due.plus(1, DateTimeUnit.DAY) else due
}

private fun FinancialTransaction.alertType() = when (type) {
    TransactionType.EXPENSE -> AlertType.OVERDUE_PAYMENT
    TransactionType.INCOME -> AlertType.EXPECTED_INCOME
    TransactionType.TRANSFER, TransactionType.ADJUSTMENT -> null
}

fun Ledger.alertItems(alerts: List<Alert>, categories: List<Category>, hideValues: Boolean): List<AlertItem> {
    val accountsById = accounts.associateBy { it.id }
    val transactionsById = transactions.associateBy { it.id }
    val categoryNames = categories.associate { it.id to it.name }
    return alerts.mapNotNull { alert ->
        if (alert.type == AlertType.STATEMENT_CLOSING) {
            val account = accountsById[alert.targetId] ?: return@mapNotNull null
            AlertItem(
                alertId = alert.id,
                type = alert.type,
                targetId = account.id,
                name = account.name,
                amountCents = null,
                currency = account.currency,
                referenceDate = alert.day.plus(1, DateTimeUnit.DAY),
                statementMonth = null,
                settled = false,
            )
        } else {
            val transaction = transactionsById[alert.targetId]?.takeIf { it.alertType() == alert.type }
                ?: return@mapNotNull null
            val account = accountsById[transaction.accountId] ?: return@mapNotNull null
            val settled = isSettled(transaction)
            if (!settled && alert.day != alertDay(transaction, alert.type)) return@mapNotNull null
            AlertItem(
                alertId = alert.id,
                type = alert.type,
                targetId = transaction.id,
                name = transaction.description.ifBlank { categoryNames[transaction.categoryId].orEmpty() }
                    .ifBlank { null },
                amountCents = transaction.amountCents.takeUnless { hideValues },
                currency = account.currency,
                referenceDate = dueDate(transaction),
                statementMonth = transaction.countingMonth.takeIf { transaction.onNextStatement },
                settled = settled,
            )
        }
    }
}

fun Ledger.alertGroups(alerts: List<Alert>, categories: List<Category>, hideValues: Boolean): List<AlertGroup> {
    val alertsById = alerts.associateBy { it.id }
    return alertItems(alerts, categories, hideValues)
        .groupBy { it.type to alertsById.getValue(it.alertId).day }
        .map { (key, items) ->
            val (type, day) = key
            val currency = items.map { it.currency }.distinct().singleOrNull()
            val amounts = items.mapNotNull { it.amountCents }
            val total = amounts.sum().takeIf { currency != null && amounts.size == items.size }
            AlertGroup(
                type = type,
                day = day,
                notifyAt = items.minOf { alertsById.getValue(it.alertId).notifyAt },
                items = items,
                totalCents = total,
                totalCurrency = currency.takeIf { total != null },
            )
        }
        .sortedWith(compareBy({ it.notifyAt }, { it.type }))
}

fun Ledger.pendingAlertGroups(alerts: List<Alert>, categories: List<Category>, hideValues: Boolean): List<AlertGroup> {
    val pendingIds = alertItems(alerts, categories, hideValues)
        .filterNot { it.settled }
        .mapTo(mutableSetOf()) { it.alertId }
    return alertGroups(alerts.filter { it.id in pendingIds }, categories, hideValues)
}

fun Ledger.alertTarget(type: AlertType, targetIds: List<String>): AlertTarget {
    val single = targetIds.singleOrNull()
    return when {
        type == AlertType.STATEMENT_CLOSING ->
            single?.takeIf { id -> accounts.any { it.id == id } }?.let(AlertTarget::Account) ?: AlertTarget.Accounts
        single == null -> AlertTarget.ToResolve
        transactions.any { it.id == single } -> AlertTarget.Entry(single)
        else -> AlertTarget.Ledger
    }
}
