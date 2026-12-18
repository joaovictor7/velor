package app.velor.core.auth.data.session

import app.velor.core.common.application.ApplicationRunner
import app.velor.core.domain.session.SessionEvents
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch

internal class SessionApplicationRunner(
    private val sessionManager: SessionManager,
    private val sessionEvents: SessionEvents,
) : ApplicationRunner {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onCreate() {
        sessionEvents.events.onEach { sessionManager.invalidate() }.launchIn(scope)
        scope.launch { sessionManager.restore() }
    }
}
