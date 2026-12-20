package app.velor.core.data.database

import app.velor.core.analytic.event.ErrorAnalyticEvent
import app.velor.core.analytic.screen.ScreenAnalytic
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.common.error.ReportableMessage

internal class AnalyticUnreadRecordsReporter(
    private val sender: AnalyticSender,
) : UnreadRecordsReporter {

    override suspend fun report(errorTypes: Collection<String>) {
        val summary = errorTypes.groupingBy { it }.eachCount().entries.sortedBy { it.key }
            .joinToString { "${it.key} x${it.value}" }
        sender.sendErrorEvent(ErrorAnalyticEvent(UnreadRecordsException("unread records: $summary"), SCREEN))
    }

    private class UnreadRecordsException(description: String) : Exception(description), ReportableMessage

    private companion object {
        val SCREEN = object : ScreenAnalytic {
            override val feature = "finance_storage"
            override val screen: String? = null
        }
    }
}
