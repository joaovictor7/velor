package app.velor.core.ui.util

import co.touchlab.kermit.Logger
import app.velor.core.analytic.event.ErrorAnalyticEvent
import app.velor.core.analytic.event.sanitizedForReport
import app.velor.core.analytic.screen.ScreenAnalytic
import app.velor.core.analytic.sender.AnalyticSender
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.flow.onStart
import kotlin.coroutines.cancellation.CancellationException

class AsyncTaskUtils(
    private val analyticSender: AnalyticSender,
    private val screenAnalytic: ScreenAnalytic,
) {

    suspend fun runAsyncTask(
        onError: (suspend (Throwable) -> Unit)? = null,
        onCompletion: (suspend () -> Unit)? = null,
        onAsyncTask: suspend () -> Unit
    ) {
        try {
            try {
                onAsyncTask()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                errorHandler(e, onError)
            } finally {
                onCompletion?.invoke()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Throwable) {
            errorHandler(e)
        }
    }

    suspend fun <T> runFlowTask(
        flow: Flow<T>,
        onStart: (suspend () -> Unit)? = null,
        onCompletion: (suspend () -> Unit)? = null,
        onError: (suspend (e: Throwable) -> Unit)? = null,
        onCollect: (param: T) -> Unit
    ) = runAsyncTask(onError, onCompletion) {
        flow.onStart { onStart?.invoke() }
            .catch { errorHandler(it, onError) }
            .onCompletion { onCompletion?.invoke() }
            .collect(onCollect)
    }

    private suspend fun errorHandler(
        error: Throwable,
        onError: (suspend (Throwable) -> Unit)? = null
    ) {
        val sanitized = error.sanitizedForReport()
        Logger.e(sanitized, "AsyncTaskError") { sanitized.message.orEmpty() }
        analyticSender.sendErrorEvent(ErrorAnalyticEvent(error, screenAnalytic))
        onError?.invoke(error)
    }
}