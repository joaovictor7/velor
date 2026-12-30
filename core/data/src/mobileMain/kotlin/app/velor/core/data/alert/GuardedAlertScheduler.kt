package app.velor.core.data.alert

import app.velor.core.domain.finance.model.AlertGroup
import app.velor.core.domain.finance.provider.AlertMessage
import app.velor.core.domain.finance.provider.AlertMessageComposer
import app.velor.core.domain.finance.provider.AlertScheduler
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.repository.AuthRepository
import kotlin.time.Instant
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal data class PreparedAlert(
    val key: String,
    val notifyAt: Instant,
    val message: AlertMessage,
    val channelName: String,
    val payload: Map<String, String>,
)

internal interface SystemAlerts {
    fun replace(upcoming: List<PreparedAlert>, due: List<PreparedAlert>)

    fun cancelAll()
}

internal class GuardedAlertScheduler(
    private val composer: AlertMessageComposer,
    private val auth: AuthRepository,
    private val system: SystemAlerts,
) : AlertScheduler {

    override val isSupported = true

    private val lock = Mutex()

    override suspend fun schedule(upcoming: List<AlertGroup>, due: List<AlertGroup>) {
        val userId = signedInUserId() ?: return
        val channelName = composer.channelName()
        val preparedUpcoming = upcoming.map { prepare(it, userId, channelName) }
        val preparedDue = due.map { prepare(it, userId, channelName) }
        lock.withLock {
            if (signedInUserId() == userId) system.replace(preparedUpcoming, preparedDue)
        }
    }

    override suspend fun cancelAll() = lock.withLock { system.cancelAll() }

    private fun signedInUserId() = (auth.authState.value as? AuthState.SignedIn)?.user?.userId

    private suspend fun prepare(group: AlertGroup, userId: String, channelName: String) = PreparedAlert(
        key = group.alertKey,
        notifyAt = group.notifyAt,
        message = composer.compose(group),
        channelName = channelName,
        payload = group.tapPayload(userId),
    )
}
