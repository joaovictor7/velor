package app.velor.core.analytic.sender

import app.velor.core.analytic.event.AnalyticEvent
import app.velor.core.analytic.event.ErrorAnalyticEvent

interface AnalyticSender {
    suspend fun sendEvent(event: AnalyticEvent)
    suspend fun sendErrorEvent(event: ErrorAnalyticEvent)
}