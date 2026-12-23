package app.velor.core.data.sync

import app.velor.core.data.background.BackgroundWorker
import app.velor.core.data.background.WorkResult
import app.velor.core.domain.finance.repository.FinanceStorage
import app.velor.core.domain.finance.repository.FinanceStorageState
import app.velor.core.domain.finance.usecase.SyncOutcome
import app.velor.core.domain.model.auth.AuthState
import app.velor.core.domain.repository.AuthRepository
import kotlinx.coroutines.flow.first
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.time.Duration
import kotlin.time.Duration.Companion.seconds

/**
 * Runs one synchronization from a cold start: waits for the session to be restored and the user database to open, and
 * gives up before [budget] ends, shorter than the 25 s the iOS executor allows, so the platform never has to kill it.
 * What did not fit stays pending for the next trigger.
 */
internal class SyncBackgroundWorker(
    private val auth: AuthRepository,
    private val storage: FinanceStorage,
    private val sync: suspend () -> SyncOutcome,
    private val reporter: SyncFailureReporter,
    private val budget: Duration = DEFAULT_BUDGET,
) : BackgroundWorker {

    override val key = SYNC_WORKER_KEY

    override suspend fun doWork(input: Map<String, String>): WorkResult = withTimeoutOrNull(budget) { guarded() }
        ?: WorkResult.Retry

    private suspend fun guarded(): WorkResult = try {
        run()
    } catch (error: CancellationException) {
        throw error
    } catch (error: Exception) {
        try {
            reporter.report(error)
        } catch (reporting: CancellationException) {
            throw reporting
        } catch (reporting: Exception) {
            // A failing reporter must not replace the result of the job.
        }
        WorkResult.Success
    }

    private suspend fun run(): WorkResult {
        val user = (auth.authState.first { it !is AuthState.Loading } as? AuthState.SignedIn)?.user
        if (user == null || user.requiresEmailVerification) return WorkResult.Success
        val opened = storage.state.first {
            it is FinanceStorageState.Ready || it is FinanceStorageState.Unreadable || it is FinanceStorageState.Failed
        }
        return when (opened) {
            FinanceStorageState.Ready -> sync().toWorkResult()
            FinanceStorageState.Failed -> WorkResult.Retry
            else -> WorkResult.Success
        }
    }

    private fun SyncOutcome.toWorkResult() = when (this) {
        is SyncOutcome.Completed,
        SyncOutcome.EmailNotVerified,
        SyncOutcome.UpdateRequired,
        SyncOutcome.SessionInvalid,
        SyncOutcome.OwnerChanged,
        is SyncOutcome.RateLimited -> WorkResult.Success
        SyncOutcome.Offline,
        SyncOutcome.ServerError,
        SyncOutcome.StorageUnavailable,
        SyncOutcome.Interrupted -> WorkResult.Retry
    }

    companion object {
        val DEFAULT_BUDGET = 20.seconds
    }
}
