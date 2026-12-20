package app.velor.core.auth.data.session

import app.velor.core.auth.usecase.AccountDataCleanup
import app.velor.core.auth.usecase.SyncAccountBestEffortUseCase
import app.velor.core.common.application.ApplicationRunner
import app.velor.core.common.provider.DispatcherProvider
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.session.SessionEvents
import co.touchlab.kermit.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlin.coroutines.cancellation.CancellationException

internal class SessionApplicationRunner(
    private val sessionManager: SessionManager,
    private val sessionEvents: SessionEvents,
    private val syncAccountBestEffort: SyncAccountBestEffortUseCase,
    private val cleanup: AccountDataCleanup,
    dispatchers: DispatcherProvider,
) : ApplicationRunner {

    private val scope = CoroutineScope(SupervisorJob() + dispatchers.default)

    override fun onCreate() {
        sessionEvents.events.onEach { sessionManager.invalidateRejected(it.rejectedToken) }.launchIn(scope)
        scope.launch { for (userId in sessionManager.refusedUsers) cleanup.onSessionRefused(userId) }
        scope.launch { for (userId in sessionManager.goneUsers) cleanup.eraseAll(userId) }
        scope.launch {
            cleanup.resumePending().forEach { sessionManager.discardStored(it) }
            restoreSession()
            val state = sessionManager.state.value
            if (state is AuthState.SignedIn && !state.user.requiresEmailVerification) syncAccountBestEffort()
        }
    }

    private suspend fun restoreSession() {
        try {
            sessionManager.restore()
        } catch (error: CancellationException) {
            throw error
        } catch (error: Throwable) {
            Logger.withTag("Session").e { "Session restore failed: ${error::class.simpleName}" }
            sessionManager.invalidate()
        }
    }
}
