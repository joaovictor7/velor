package app.velor.shared.alert

import app.velor.core.designsystem.resources.month_in_sentence
import app.velor.core.designsystem.util.formatMoney
import app.velor.core.domain.finance.model.AlertGroup
import app.velor.core.domain.finance.model.AlertItem
import app.velor.core.domain.finance.model.AlertType
import app.velor.core.domain.finance.provider.AlertMessage
import app.velor.core.domain.finance.provider.AlertMessageComposer
import app.velor.shared.resources.Res
import app.velor.shared.resources.alert_channel
import app.velor.shared.resources.alert_due_yesterday
import app.velor.shared.resources.alert_due_yesterday_unnamed
import app.velor.shared.resources.alert_expected_today_unnamed
import app.velor.shared.resources.alert_income_title
import app.velor.shared.resources.alert_more_names
import app.velor.shared.resources.alert_on_statement
import app.velor.shared.resources.alert_on_statement_unnamed
import app.velor.shared.resources.alert_overdue_title
import app.velor.shared.resources.alert_statement_body
import app.velor.shared.resources.alert_statement_title
import app.velor.shared.resources.alert_two_names
import app.velor.shared.resources.alert_unnamed
import app.velor.shared.resources.alert_with_amount
import kotlin.math.abs
import org.jetbrains.compose.resources.getPluralString
import org.jetbrains.compose.resources.getString
import org.jetbrains.compose.resources.getStringArray
import app.velor.core.designsystem.resources.Res as DesignSystemRes

internal class ResourceAlertMessageComposer : AlertMessageComposer {

    override suspend fun compose(group: AlertGroup): AlertMessage {
        val count = group.items.size
        val title = when (group.type) {
            AlertType.OVERDUE_PAYMENT -> Res.plurals.alert_overdue_title
            AlertType.EXPECTED_INCOME -> Res.plurals.alert_income_title
            AlertType.STATEMENT_CLOSING -> Res.plurals.alert_statement_title
        }
        return AlertMessage(title = getPluralString(title, count, count), body = body(group))
    }

    override suspend fun channelName() = getString(Res.string.alert_channel)

    private suspend fun body(group: AlertGroup): String {
        if (group.type == AlertType.STATEMENT_CLOSING) {
            return getPluralString(Res.plurals.alert_statement_body, group.items.size, names(group.items))
        }
        val single = group.items.singleOrNull()
        val text = when {
            single != null && group.type == AlertType.OVERDUE_PAYMENT -> overdueText(single)
            single != null && single.name == null -> getString(Res.string.alert_expected_today_unnamed)
            else -> names(group.items)
        }
        val cents = group.totalCents
        val currency = group.totalCurrency
        return if (cents == null || currency == null) {
            text
        } else {
            getString(Res.string.alert_with_amount, text, formatMoney(abs(cents), currency))
        }
    }

    private suspend fun overdueText(item: AlertItem): String {
        val name = item.name
        val month = item.statementMonth ?: return if (name == null) {
            getString(Res.string.alert_due_yesterday_unnamed)
        } else {
            getString(Res.string.alert_due_yesterday, name)
        }
        val monthName = getStringArray(DesignSystemRes.array.month_in_sentence)[month.month.ordinal]
        return if (name == null) {
            getString(Res.string.alert_on_statement_unnamed, monthName)
        } else {
            getString(Res.string.alert_on_statement, name, monthName)
        }
    }

    private suspend fun names(items: List<AlertItem>): String {
        val first = name(items.first())
        if (items.size == 1) return first
        val second = name(items[1])
        return if (items.size == 2) {
            getString(Res.string.alert_two_names, first, second)
        } else {
            getString(Res.string.alert_more_names, first, second, items.size - 2)
        }
    }

    private suspend fun name(item: AlertItem) = item.name ?: getString(Res.string.alert_unnamed)
}
