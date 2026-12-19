package app.velor.core.data.database

import app.velor.core.analytic.event.ErrorAnalyticEvent
import app.velor.core.analytic.screen.ScreenAnalytic
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.common.error.ReportableMessage

internal class AnalyticUserDatabaseFailureReporter(
    private val sender: AnalyticSender,
) : UserDatabaseFailureReporter {

    override suspend fun report(failure: UserDatabaseFailure, cause: Throwable) {
        val types = generateSequence(cause) { it.cause?.takeIf { next -> next !== it } }
            .take(MAX_CHAIN_DEPTH)
            .joinToString(" caused by ") { it::class.simpleName ?: "Throwable" }
        val error = StorageFailureException("${failure.name.lowercase()}: $types")
        sender.sendErrorEvent(ErrorAnalyticEvent(error, SCREEN))
    }

    private class StorageFailureException(description: String) : Exception(description), ReportableMessage

    private companion object {
        const val MAX_CHAIN_DEPTH = 8
        val SCREEN = object : ScreenAnalytic {
            override val feature = "finance_storage"
            override val screen: String? = null
        }
    }
}
