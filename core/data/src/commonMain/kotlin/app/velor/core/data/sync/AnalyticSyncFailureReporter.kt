package app.velor.core.data.sync

import app.velor.core.analytic.event.ErrorAnalyticEvent
import app.velor.core.analytic.screen.ScreenAnalytic
import app.velor.core.analytic.sender.AnalyticSender
import app.velor.core.common.error.ReportableMessage

internal class AnalyticSyncFailureReporter(private val sender: AnalyticSender) : SyncFailureReporter {

    override suspend fun report(error: Throwable) {
        val types = generateSequence(error) { it.cause?.takeIf { next -> next !== it } }
            .take(MAX_CHAIN_DEPTH)
            .joinToString(" caused by ") { it::class.simpleName ?: "Throwable" }
        sender.sendErrorEvent(ErrorAnalyticEvent(SyncFailureException("sync: $types"), SCREEN))
    }

    private class SyncFailureException(description: String) : Exception(description), ReportableMessage

    private companion object {
        const val MAX_CHAIN_DEPTH = 8
        val SCREEN = object : ScreenAnalytic {
            override val feature = "sync"
            override val screen: String? = null
        }
    }
}
