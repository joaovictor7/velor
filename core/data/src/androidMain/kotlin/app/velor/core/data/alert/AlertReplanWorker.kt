package app.velor.core.data.alert

import app.velor.core.data.background.BackgroundWorker
import app.velor.core.data.background.WorkResult
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.repository.AuthRepository
import co.touchlab.kermit.Logger
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

internal class AlertReplanWorker(
    private val auth: AuthRepository,
    private val storage: FinanceStorage,
    private val replan: suspend () -> Unit,
    private val budget: Duration = 20.seconds,
) : BackgroundWorker {

    override val key = ALERT_REPLAN_WORKER_KEY

    override suspend fun doWork(): WorkResult = withTimeoutOrNull(budget) { guarded() }
        ?: WorkResult.Retry

    private suspend fun guarded(): WorkResult = try {
        run()
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        Logger.w(tag = TAG) { "Could not replan the alerts: ${error::class.simpleName}" }
        WorkResult.Retry
    }

    private suspend fun run(): WorkResult {
        val user = (auth.authState.first { it !is AuthState.Loading } as? AuthState.SignedIn)?.user
        if (user == null || user.requiresEmailVerification) return WorkResult.Success
        val opened = storage.state.first {
            it is FinanceStorageState.Ready || it is FinanceStorageState.Unreadable || it is FinanceStorageState.Failed
        }
        if (opened == FinanceStorageState.Failed) return WorkResult.Retry
        if (opened == FinanceStorageState.Ready) replan()
        return WorkResult.Success
    }

    private companion object {
        const val TAG = "AlertReplanWorker"
    }
}
