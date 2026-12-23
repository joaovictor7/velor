package app.velor.core.auth.usecase

import app.velor.core.domain.model.bff.BffHealthResult
import app.velor.core.domain.repository.BffHealthRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

class WarmUpServerUseCase(
    private val healthRepository: BffHealthRepository,
    private val scope: CoroutineScope,
    private val clock: Clock = Clock.System,
) {

    private var running: Job? = null
    private var lastCallAt: Instant? = null

    /**
     * Wakes a server that is stopped while idle, in the background and ignoring the answer. Does nothing while a call
     * is running, within five minutes of the last one or without a configured server.
     */
    operator fun invoke() {
        if (running?.isActive == true || calledRecently()) return
        running = scope.launch {
            val startedAt = clock.now()
            try {
                if (healthRepository.check() != BffHealthResult.NotConfigured) lastCallAt = startedAt
            } catch (error: CancellationException) {
                throw error
            } catch (ignored: Exception) {
                lastCallAt = startedAt
            }
        }
    }

    private fun calledRecently(): Boolean {
        val last = lastCallAt ?: return false
        return clock.now() - last in Duration.ZERO..<INTERVAL
    }

    private companion object {
        val INTERVAL = 5.minutes
    }
}
